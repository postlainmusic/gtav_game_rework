use anyhow::{Context, Result};
use rusqlite::{params, Connection};
use serde::Serialize;
use std::{env, fs::File, io::Read, path::{Path, PathBuf}};
use walkdir::WalkDir;

const SCHEMA: &str = r#"
CREATE TABLE IF NOT EXISTS files (
  path_hash TEXT PRIMARY KEY, relative_path TEXT NOT NULL,
  size_bytes INTEGER NOT NULL, modified_ns TEXT NOT NULL,
  kind TEXT NOT NULL, header_hex TEXT NOT NULL,
  inspected_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS files_kind ON files(kind);
"#;

#[derive(Serialize)]
struct Summary { files: i64, bytes: i64, rpf_candidates: i64, errors: u64 }

fn classify(head: &[u8], name: &str) -> &'static str {
    if head.starts_with(b"RPF") { "rpf_signature" }
    else if head.starts_with(b"\x7fELF") { "elf" }
    else if head.starts_with(b"MZ") { "pe" }
    else if head.starts_with(b"dex\n") { "dex" }
    else if head.starts_with(b"PK\x03\x04") { "zip" }
    else if name.to_ascii_lowercase().ends_with(".rpf") { "rpf_unknown_header" }
    else { "unknown" }
}

fn update_file(conn: &Connection, base: &Path, path: &Path) -> Result<bool> {
    let relative = path.strip_prefix(base)?.to_string_lossy().into_owned();
    let meta = path.metadata().with_context(|| format!("stat {relative}"))?;
    let modified_ns = meta.modified()
        .ok().and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
        .map(|d| d.as_nanos().to_string()).unwrap_or_default();
    let digest = blake3::hash(relative.as_bytes()).to_hex().to_string();
    let previous = conn.query_row(
        "SELECT size_bytes, modified_ns FROM files WHERE path_hash=?1",
        params![digest], |r| Ok((r.get::<_, u64>(0)?, r.get::<_, String>(1)?))
    ).ok();
    if previous == Some((meta.len(), modified_ns.clone())) { return Ok(false); }
    let mut head = [0u8; 32];
    let mut file = File::open(path).with_context(|| format!("open {relative}"))?;
    let read_len = file.read(&mut head)?;
    let head = &head[..read_len];
    let kind = classify(head, &relative);
    let header_hex: String = head.iter().map(|b| format!("{b:02x}")).collect();
    conn.execute(
        "INSERT INTO files(path_hash,relative_path,size_bytes,modified_ns,kind,header_hex) VALUES (?1,?2,?3,?4,?5,?6) ON CONFLICT(path_hash) DO UPDATE SET size_bytes=excluded.size_bytes,modified_ns=excluded.modified_ns,kind=excluded.kind,header_hex=excluded.header_hex,inspected_at=CURRENT_TIMESTAMP",
        params![digest, relative, meta.len(), modified_ns, kind, header_hex]
    )?;
    Ok(true)
}

fn summary(conn: &Connection, errors: u64) -> Result<Summary> {
    let (files, bytes, rpf_candidates): (i64,i64,i64) = conn.query_row(
        "SELECT COUNT(*), COALESCE(SUM(size_bytes),0), COALESCE(SUM(CASE WHEN kind LIKE 'rpf%' THEN 1 ELSE 0 END),0) FROM files", [], |r| Ok((r.get(0)?,r.get(1)?,r.get(2)?))
    )?;
    Ok(Summary { files, bytes, rpf_candidates, errors })
}

fn main() -> Result<()> {
    let args: Vec<String> = env::args().collect();
    if args.len() < 4 || (args[1] != "scan" && args[1] != "summary") {
        anyhow::bail!("Usage: scanner scan <root> --db <db.sqlite> | scanner summary --db <db.sqlite>");
    }
    let db_idx = args.iter().position(|x| x == "--db").context("missing --db")?;
    let db = args.get(db_idx+1).context("missing db filename")?;
    let conn = Connection::open(db)?;
    conn.execute_batch(SCHEMA)?;
    let mut errors = 0;
    if args[1] == "scan" {
        let root = PathBuf::from(&args[2]).canonicalize().context("scan root not found")?;
        for entry in WalkDir::new(&root).follow_links(false) {
            match entry {
                Ok(e) if e.file_type().is_file() => {
                    if let Err(err) = update_file(&conn, &root, e.path()) {
                        errors += 1;
                        eprintln!("scan error: {err:#}");
                    }
                }
                Err(err) => { errors += 1; eprintln!("walk error: {err}"); }
                _ => {}
            }
        }
    }
    println!("{}", serde_json::to_string_pretty(&summary(&conn, errors)?)?);
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test] fn headers() {
        assert_eq!(classify(b"RPF7abc", "a.rpf"), "rpf_signature");
        assert_eq!(classify(b"\x7fELF", "a.so"), "elf");
        assert_eq!(classify(b"abcd", "a.rpf"), "rpf_unknown_header");
    }
    #[test] fn catalog() {
        let conn=Connection::open_in_memory().unwrap();
        conn.execute_batch(SCHEMA).unwrap();
        assert_eq!(summary(&conn,0).unwrap().files,0);
    }
}
