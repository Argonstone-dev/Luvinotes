//! Rust core untuk RustVideoPlayer, diekspos ke Kotlin lewat UniFFI (proc-macro, tanpa UDL).
//!
//! Isinya parser subtitle eksternal (.srt / .vtt). Decoding video/audio
//! dikerjakan Media3/ExoPlayer di sisi Kotlin.

use std::sync::Arc;

uniffi::setup_scaffolding!();

struct Cue {
    start_ms: i64,
    end_ms: i64,
    text: String,
}

/// Dokumen subtitle yang sudah di-parse. Dibuat dari isi file .srt / .vtt.
#[derive(uniffi::Object)]
pub struct SubtitleDocument {
    cues: Vec<Cue>,
}

#[uniffi::export]
impl SubtitleDocument {
    /// Parse isi file subtitle (SRT atau WebVTT). Baris yang rusak dilewati.
    #[uniffi::constructor]
    pub fn parse(content: String) -> Arc<Self> {
        Arc::new(Self {
            cues: parse_cues(&content),
        })
    }

    /// Jumlah cue yang berhasil di-parse.
    pub fn cue_count(&self) -> u32 {
        self.cues.len() as u32
    }

    /// Teks subtitle yang aktif di posisi tertentu (ms), atau None kalau tidak ada.
    pub fn text_at(&self, position_ms: i64) -> Option<String> {
        let active: Vec<&str> = self
            .cues
            .iter()
            .filter(|c| position_ms >= c.start_ms && position_ms < c.end_ms)
            .map(|c| c.text.as_str())
            .collect();
        if active.is_empty() {
            None
        } else {
            Some(active.join("\n"))
        }
    }
}

/// Versi crate ini, buat ditampilkan di layar About.
#[uniffi::export]
pub fn core_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

fn parse_timestamp(s: &str) -> Option<i64> {
    let normalized = s.trim().replace(',', ".");
    let parts: Vec<&str> = normalized.split(':').collect();
    let (hours, minutes, seconds_part) = match parts.len() {
        3 => (
            parts[0].trim().parse::<i64>().ok()?,
            parts[1].trim().parse::<i64>().ok()?,
            parts[2],
        ),
        2 => (0, parts[0].trim().parse::<i64>().ok()?, parts[1]),
        _ => return None,
    };
    let mut sec_iter = seconds_part.split('.');
    let seconds = sec_iter.next()?.trim().parse::<i64>().ok()?;
    let millis = match sec_iter.next() {
        Some(frac) => {
            let digits: String = frac.trim().chars().take(3).collect();
            let padded = format!("{:0<3}", digits);
            padded.parse::<i64>().ok()?
        }
        None => 0,
    };
    Some(((hours * 60 + minutes) * 60 + seconds) * 1000 + millis)
}

fn parse_time_line(line: &str) -> Option<(i64, i64)> {
    let mut it = line.splitn(2, "-->");
    let start_part = it.next()?;
    let end_part = it.next()?;
    let start = parse_timestamp(start_part)?;
    // Setelah timestamp akhir di VTT bisa ada setting ("align:start position:0%")
    let end_token = end_part.split_whitespace().next()?;
    let end = parse_timestamp(end_token)?;
    Some((start, end))
}

/// Buang tag HTML (<i>, <b>, <c.color>) dan override ASS ({\an8}).
fn strip_markup(line: &str) -> String {
    let mut out = String::with_capacity(line.len());
    let mut in_tag = false;
    let mut in_brace = false;
    for ch in line.chars() {
        match ch {
            '<' => in_tag = true,
            '>' if in_tag => in_tag = false,
            '{' => in_brace = true,
            '}' if in_brace => in_brace = false,
            _ if in_tag || in_brace => {}
            _ => out.push(ch),
        }
    }
    out
}

fn parse_cues(content: &str) -> Vec<Cue> {
    let text = content
        .trim_start_matches('\u{feff}')
        .replace("\r\n", "\n")
        .replace('\r', "\n");

    let mut cues: Vec<Cue> = Vec::new();
    for block in text.split("\n\n") {
        let mut lines = block.lines();
        let mut timing: Option<(i64, i64)> = None;
        for line in lines.by_ref() {
            if line.contains("-->") {
                timing = parse_time_line(line);
                break;
            }
        }
        let (start_ms, end_ms) = match timing {
            Some(t) => t,
            None => continue,
        };
        let body: Vec<String> = lines
            .map(|l| strip_markup(l).trim().to_string())
            .filter(|l| !l.is_empty())
            .collect();
        if body.is_empty() {
            continue;
        }
        cues.push(Cue {
            start_ms,
            end_ms,
            text: body.join("\n"),
        });
    }
    cues.sort_by_key(|c| c.start_ms);
    cues
}
