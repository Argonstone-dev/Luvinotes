use std::fs::File;
use std::io::{BufRead, BufReader};
use std::path::Path;
use anyhow::Result;

#[derive(Debug, Clone)]
pub struct SubtitleEntry {
    pub start_ms: i64,
    pub end_ms: i64,
    pub text: String,
}

pub fn parse_srt(path: &Path) -> Result<Vec<SubtitleEntry>> {
    let file = File::open(path)?;
    let reader = BufReader::new(file);
    let mut entries = Vec::new();
    let mut lines = reader.lines().peekable();
    
    while lines.peek().is_some() {
        // Skip index line
        let _ = lines.next();
        
        // Time line
        let time_line = match lines.next() {
            Some(Ok(line)) => line,
            _ => break,
        };
        
        let (start, end) = parse_time_line(&time_line)?;
        
        // Text lines (until empty line)
        let mut text = String::new();
        for line in lines.by_ref() {
            let line = line?;
            if line.trim().is_empty() {
                break;
            }
            if !text.is_empty() {
                text.push('
');
            }
            text.push_str(&line);
        }
        
        entries.push(SubtitleEntry {
            start_ms: start,
            end_ms: end,
            text,
        });
    }
    
    Ok(entries)
}

fn parse_time_line(line: &str) -> Result<(i64, i64)> {
    let parts: Vec<&str> = line.split("-->").collect();
    if parts.len() != 2 {
        return Err(anyhow::anyhow!("Invalid time line"));
    }
    Ok((parse_timestamp(parts[0].trim())?, parse_timestamp(parts[1].trim())?))
}

fn parse_timestamp(ts: &str) -> Result<i64> {
    // HH:MM:SS,mmm
    let parts: Vec<&str> = ts.split(':').collect();
    if parts.len() != 3 {
        return Err(anyhow::anyhow!("Invalid timestamp"));
    }
    let hours: i64 = parts[0].parse()?;
    let minutes: i64 = parts[1].parse()?;
    let sec_parts: Vec<&str> = parts[2].split(',').collect();
    let seconds: i64 = sec_parts[0].parse()?;
    let millis: i64 = sec_parts.get(1).unwrap_or(&"0").parse()?;
    Ok(((hours * 3600 + minutes * 60 + seconds) * 1000) + millis)
}

pub fn parse_vtt(path: &Path) -> Result<Vec<SubtitleEntry>> {
    let file = File::open(path)?;
    let reader = BufReader::new(file);
    let mut entries = Vec::new();
    
    for line in reader.lines() {
        let line = line?;
        if line.contains("-->") {
            let parts: Vec<&str> = line.split("-->").collect();
            if parts.len() == 2 {
                let start = parse_vtt_timestamp(parts[0].trim())?;
                let end = parse_vtt_timestamp(parts[1].split_whitespace().next().unwrap_or("0"))?;
                
                // Read text lines
                let mut text = String::new();
                // Simplified - real impl would read until blank line
                entries.push(SubtitleEntry { start_ms: start, end_ms: end, text });
            }
        }
    }
    Ok(entries)
}

fn parse_vtt_timestamp(ts: &str) -> Result<i64> {
    // HH:MM:SS.mmm
    let parts: Vec<&str> = ts.split(':').collect();
    if parts.len() != 3 {
        return Err(anyhow::anyhow!("Invalid VTT timestamp"));
    }
    let hours: i64 = parts[0].parse()?;
    let minutes: i64 = parts[1].parse()?;
    let sec_parts: Vec<&str> = parts[2].split('.').collect();
    let seconds: i64 = sec_parts[0].parse()?;
    let millis: i64 = sec_parts.get(1).unwrap_or(&"0").parse()?;
    Ok(((hours * 3600 + minutes * 60 + seconds) * 1000) + millis)
}
