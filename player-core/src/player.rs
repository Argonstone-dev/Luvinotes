use std::sync::{Arc, Mutex};
use std::collections::HashMap;
use std::time::Duration;
use anyhow::{Result, anyhow};
use ffmpeg_next as ffmpeg;
use parking_lot::RwLock;
use once_cell::sync::Lazy;

use crate::ffi::{PlayerState, AspectRatio, AudioTrack, SubtitleTrack, SubtitleStyle, Size};

static FFMPEG_INIT: Lazy<()> = Lazy::new(|| {
    ffmpeg::init().unwrap();
    ffmpeg::log::set_level(ffmpeg::log::Level::Info);
});

pub struct PlayerEngine {
    inner: Arc<Mutex<PlayerInner>>,
    callbacks: Arc<RwLock<Option<Box<dyn PlayerCallbacks + Send + Sync>>>>,
}

pub trait PlayerCallbacks: Send + Sync {
    fn on_state_changed(&self, state: PlayerState);
    fn on_position_changed(&self, position: i64, duration: i64);
    fn on_error(&self, message: String);
    fn on_buffering(&self, buffering: bool);
    fn on_tracks_updated(&self);
}

struct PlayerInner {
    format_ctx: Option<ffmpeg::format::context::Input>,
    video_stream_idx: Option<usize>,
    audio_stream_idx: Option<usize>,
    subtitle_stream_idx: Option<usize>,
    video_decoder: Option<ffmpeg::decoder::Video>,
    audio_decoder: Option<ffmpeg::decoder::Audio>,
    subtitle_decoder: Option<ffmpeg::decoder::Subtitle>,
    
    state: PlayerState,
    position: i64,
    duration: i64,
    speed: f32,
    volume: f32,
    
    audio_tracks: Vec<AudioTrack>,
    subtitle_tracks: Vec<SubtitleTrack>,
    
    subtitle_delay: i64,
    subtitle_style: SubtitleStyle,
    aspect_ratio: AspectRatio,
    
    surface: Option<*mut std::ffi::c_void>,
    
    // For seeking
    seek_tx: Option<std::sync::mpsc::Sender<i64>>,
}

impl PlayerEngine {
    pub fn new() -> Self {
        Lazy::force(&FFMPEG_INIT);
        
        Self {
            inner: Arc::new(Mutex::new(PlayerInner {
                format_ctx: None,
                video_stream_idx: None,
                audio_stream_idx: None,
                subtitle_stream_idx: None,
                video_decoder: None,
                audio_decoder: None,
                subtitle_decoder: None,
                state: PlayerState::Idle,
                position: 0,
                duration: 0,
                speed: 1.0,
                volume: 1.0,
                audio_tracks: Vec::new(),
                subtitle_tracks: Vec::new(),
                subtitle_delay: 0,
                subtitle_style: SubtitleStyle::default(),
                aspect_ratio: AspectRatio::Fit,
                surface: None,
                seek_tx: None,
            })),
            callbacks: Arc::new(RwLock::new(None)),
        }
    }

    pub fn set_callbacks(&self, callbacks: Box<dyn PlayerCallbacks + Send + Sync>) {
        *self.callbacks.write() = Some(callbacks);
    }

    fn emit_state(&self, state: PlayerState) {
        let mut inner = self.inner.lock().unwrap();
        inner.state = state;
        if let Some(cb) = self.callbacks.read().as_ref() {
            cb.on_state_changed(state);
        }
    }

    pub fn open(&self, url: String, options: Option<HashMap<String, String>>) -> Result<()> {
        let mut inner = self.inner.lock().unwrap();
        
        self.emit_state(PlayerState::Preparing);
        
        let mut opts = ffmpeg::Dictionary::new();
        if let Some(map) = options {
            for (k, v) in map {
                opts.set(&k, &v);
            }
        }
        // Network tuning
        opts.set("rtsp_transport", "tcp");
        opts.set("stimeout", "5000000");
        opts.set("rw_timeout", "5000000");
        
        let ictx = ffmpeg::format::input(&url)?;
        
        // Find streams
        let mut video_idx = None;
        let mut audio_idx = None;
        let mut subtitle_idx = None;
        
        for (i, stream) in ictx.streams().enumerate() {
            match stream.parameters().medium() {
                ffmpeg::media::Type::Video if video_idx.is_none() => video_idx = Some(i),
                ffmpeg::media::Type::Audio if audio_idx.is_none() => audio_idx = Some(i),
                ffmpeg::media::Type::Subtitle if subtitle_idx.is_none() => subtitle_idx = Some(i),
                _ => {}
            }
        }
        
        inner.video_stream_idx = video_idx;
        inner.audio_stream_idx = audio_idx;
        inner.subtitle_stream_idx = subtitle_idx;
        inner.format_ctx = Some(ictx);
        
        // Build track lists
        self.rebuild_tracks(&mut inner);
        
        // Open decoders
        if let Some(idx) = video_idx {
            let stream = inner.format_ctx.as_ref().unwrap().stream(idx).unwrap();
            let codec = ffmpeg::decoder::find(stream.parameters())
                .ok_or_else(|| anyhow!("Video codec not found"))?;
            let mut decoder = codec.open_as(stream.parameters())?;
            // Enable hardware acceleration if available
            decoder.set_hw_device_type(ffmpeg::hwdevice::Type::MediaCodec);
            inner.video_decoder = Some(decoder);
        }
        
        if let Some(idx) = audio_idx {
            let stream = inner.format_ctx.as_ref().unwrap().stream(idx).unwrap();
            let codec = ffmpeg::decoder::find(stream.parameters())
                .ok_or_else(|| anyhow!("Audio codec not found"))?;
            inner.audio_decoder = Some(codec.open_as(stream.parameters())?);
        }
        
        if let Some(idx) = subtitle_idx {
            let stream = inner.format_ctx.as_ref().unwrap().stream(idx).unwrap();
            let codec = ffmpeg::decoder::find(stream.parameters())
                .ok_or_else(|| anyhow!("Subtitle codec not found"))?;
            inner.subtitle_decoder = Some(codec.open_as(stream.parameters())?);
        }
        
        // Duration
        if let Some(ctx) = &inner.format_ctx {
            inner.duration = (ctx.duration() as f64 / ffmpeg::ffi::AV_TIME_BASE as f64 * 1000.0) as i64;
        }
        
        self.emit_state(PlayerState::Prepared);
        Ok(())
    }

    fn rebuild_tracks(&self, inner: &mut PlayerInner) {
        if let Some(ctx) = &inner.format_ctx {
            inner.audio_tracks.clear();
            inner.subtitle_tracks.clear();
            
            for (i, stream) in ctx.streams().enumerate() {
                let params = stream.parameters();
                match params.medium() {
                    ffmpeg::media::Type::Audio => {
                        let codec_name = params.codec_id().name().unwrap_or("unknown");
                        inner.audio_tracks.push(AudioTrack {
                            index: i as i32,
                            name: stream.name().unwrap_or("Audio").to_string(),
                            language: stream.language().unwrap_or("und").to_string(),
                            codec: codec_name.to_string(),
                            channels: params.channels() as i32,
                            sample_rate: params.sample_rate() as i32,
                        });
                    }
                    ffmpeg::media::Type::Subtitle => {
                        inner.subtitle_tracks.push(SubtitleTrack {
                            index: i as i32,
                            name: stream.name().unwrap_or("Subtitle").to_string(),
                            language: stream.language().unwrap_or("und").to_string(),
                            isExternal: false,
                            path: String::new(),
                        });
                    }
                    _ => {}
                }
            }
        }
        if let Some(cb) = self.callbacks.read().as_ref() {
            cb.on_tracks_updated();
        }
    }

    pub fn prepare_async(&self) {
        // Already prepared in open() for simplicity
        self.emit_state(PlayerState::Prepared);
    }

    pub fn play(&self) {
        self.emit_state(PlayerState::Playing);
        self.start_decode_loop();
    }

    pub fn pause(&self) {
        self.emit_state(PlayerState::Paused);
    }

    pub fn stop(&self) {
        self.emit_state(PlayerState::Idle);
        let mut inner = self.inner.lock().unwrap();
        inner.position = 0;
    }

    pub fn seek(&self, position_ms: i64) {
        let mut inner = self.inner.lock().unwrap();
        if let Some(ctx) = &mut inner.format_ctx {
            let ts = (position_ms as f64 / 1000.0 * ffmpeg::ffi::AV_TIME_BASE as f64) as i64;
            ctx.seek(ts, ..ts).ok();
            inner.position = position_ms;
            
            // Flush decoders
            if let Some(dec) = &mut inner.video_decoder { dec.flush(); }
            if let Some(dec) = &mut inner.audio_decoder { dec.flush(); }
            if let Some(dec) = &mut inner.subtitle_decoder { dec.flush(); }
        }
    }

    pub fn set_speed(&self, speed: f32) {
        let mut inner = self.inner.lock().unwrap();
        inner.speed = speed.clamp(0.25, 4.0);
    }

    pub fn set_volume(&self, volume: f32) {
        let mut inner = self.inner.lock().unwrap();
        inner.volume = volume.clamp(0.0, 1.0);
    }

    pub fn get_audio_tracks(&self) -> Vec<AudioTrack> {
        self.inner.lock().unwrap().audio_tracks.clone()
    }

    pub fn select_audio_track(&self, index: i32) {
        let mut inner = self.inner.lock().unwrap();
        if index >= 0 && (index as usize) < inner.audio_tracks.len() {
            inner.audio_stream_idx = Some(index as usize);
            // Reopen decoder
            if let Some(ctx) = &inner.format_ctx {
                let stream = ctx.stream(index as usize).unwrap();
                let codec = ffmpeg::decoder::find(stream.parameters()).unwrap();
                inner.audio_decoder = Some(codec.open_as(stream.parameters()).unwrap());
            }
        }
    }

    pub fn get_subtitle_tracks(&self) -> Vec<SubtitleTrack> {
        self.inner.lock().unwrap().subtitle_tracks.clone()
    }

    pub fn select_subtitle_track(&self, index: i32) {
        let mut inner = self.inner.lock().unwrap();
        if index >= 0 && (index as usize) < inner.subtitle_tracks.len() {
            inner.subtitle_stream_idx = Some(index as usize);
            if let Some(ctx) = &inner.format_ctx {
                let stream = ctx.stream(index as usize).unwrap();
                let codec = ffmpeg::decoder::find(stream.parameters()).unwrap();
                inner.subtitle_decoder = Some(codec.open_as(stream.parameters()).unwrap());
            }
        }
    }

    pub fn set_subtitle_delay(&self, delay_ms: i64) {
        self.inner.lock().unwrap().subtitle_delay = delay_ms;
    }

    pub fn set_subtitle_style(&self, style: SubtitleStyle) {
        self.inner.lock().unwrap().subtitle_style = style;
    }

    pub fn set_aspect_ratio(&self, ratio: AspectRatio) {
        self.inner.lock().unwrap().aspect_ratio = ratio;
    }

    pub fn set_surface(&self, surface: *mut std::ffi::c_void) {
        self.inner.lock().unwrap().surface = Some(surface);
    }

    pub fn get_video_size(&self) -> Size {
        let inner = self.inner.lock().unwrap();
        if let Some(ctx) = &inner.format_ctx {
            if let Some(idx) = inner.video_stream_idx {
                if let Some(stream) = ctx.stream(idx) {
                    let params = stream.parameters();
                    return Size { width: params.width() as i32, height: params.height() as i32 };
                }
            }
        }
        Size { width: 0, height: 0 }
    }

    pub fn get_state(&self) -> PlayerState {
        self.inner.lock().unwrap().state
    }

    pub fn get_position(&self) -> i64 {
        self.inner.lock().unwrap().position
    }

    pub fn get_duration(&self) -> i64 {
        self.inner.lock().unwrap().duration
    }

    pub fn get_speed(&self) -> f32 {
        self.inner.lock().unwrap().speed
    }

    pub fn release(&self) {
        let mut inner = self.inner.lock().unwrap();
        inner.format_ctx = None;
        inner.video_decoder = None;
        inner.audio_decoder = None;
        inner.subtitle_decoder = None;
        inner.surface = None;
        self.emit_state(PlayerState::Idle);
    }

    fn start_decode_loop(&self) {
        let inner = self.inner.clone();
        let callbacks = self.callbacks.clone();
        
        std::thread::spawn(move || {
            let mut last_pos_update = std::time::Instant::now();
            
            loop {
                let (state, speed, duration, video_idx, audio_idx, subtitle_idx, 
                     mut video_dec, mut audio_dec, mut subtitle_dec, mut fmt_ctx) = {
                    let guard = inner.lock().unwrap();
                    (guard.state, guard.speed, guard.duration,
                     guard.video_stream_idx, guard.audio_stream_idx, guard.subtitle_stream_idx,
                     guard.video_decoder.take(), guard.audio_decoder.take(), guard.subtitle_decoder.take(),
                     guard.format_ctx.take())
                };
                
                if state != PlayerState::Playing {
                    // Put decoders back
                    let mut guard = inner.lock().unwrap();
                    guard.video_decoder = video_dec;
                    guard.audio_decoder = audio_dec;
                    guard.subtitle_decoder = subtitle_dec;
                    guard.format_ctx = fmt_ctx;
                    
                    if state == PlayerState::Idle || state == PlayerState::Error {
                        break;
                    }
                    std::thread::sleep(Duration::from_millis(50));
                    continue;
                }
                
                if let Some(ctx) = &mut fmt_ctx {
                    // Read packets
                    while let Some((stream, mut packet)) = ctx.packets().next() {
                        let stream_idx = stream.index();
                        
                        if Some(stream_idx) == video_idx {
                            if let Some(dec) = &mut video_dec {
                                dec.send_packet(&packet).ok();
                                while let Ok(frame) = dec.receive_frame() {
                                    // Render frame to surface (ANativeWindow)
                                    Self::render_frame(&inner, &frame);
                                    
                                    let pts = frame.pts().unwrap_or(0);
                                    let time_base = stream.time_base();
                                    let pos_ms = (pts as f64 * time_base.0 as f64 / time_base.1 as f64 * 1000.0) as i64;
                                    
                                    let mut guard = inner.lock().unwrap();
                                    guard.position = pos_ms;
                                    
                                    if last_pos_update.elapsed().as_millis() > 200 {
                                        if let Some(cb) = callbacks.read().as_ref() {
                                            cb.on_position_changed(pos_ms, duration);
                                        }
                                        last_pos_update = std::time::Instant::now();
                                    }
                                }
                            }
                        } else if Some(stream_idx) == audio_idx {
                            // Audio decoding - would send to AudioTrack in real impl
                            if let Some(dec) = &mut audio_dec {
                                dec.send_packet(&packet).ok();
                                let _ = dec.receive_frame();
                            }
                        } else if Some(stream_idx) == subtitle_idx {
                            if let Some(dec) = &mut subtitle_dec {
                                dec.send_packet(&packet).ok();
                                let _ = dec.receive_frame();
                            }
                        }
                    }
                }
                
                // Put decoders back
                let mut guard = inner.lock().unwrap();
                guard.video_decoder = video_dec;
                guard.audio_decoder = audio_dec;
                guard.subtitle_decoder = subtitle_dec;
                guard.format_ctx = fmt_ctx;
                
                if guard.state != PlayerState::Playing {
                    continue;
                }
                
                std::thread::sleep(Duration::from_millis(10));
            }
        });
    }

    fn render_frame(inner: &Arc<Mutex<PlayerInner>>, frame: &ffmpeg::frame::Video) {
        let surface = {
            let guard = inner.lock().unwrap();
            guard.surface
        };
        
        if let Some(surface_ptr) = surface {
            // In real implementation: use ANativeWindow_fromSurface + ANativeWindow_lock
            // For now, this is a placeholder
        }
    }
}

impl Default for SubtitleStyle {
    fn default() -> Self {
        Self {
            font_size: 24.0,
            font_color: 0xFFFFFFFF,
            outline_color: 0xFF000000,
            background_color: 0x80000000,
            bold: false,
            italic: false,
            alignment: 2,
            margin_v: 20,
        }
    }
}
