// the youtube music account: the cookie jar that signs requests, read from a browser the listener is already signed
// into or pasted by hand, and the sapisidhash every signed request carries. a port of sonara's kotlin desktop
// sign-in (DesktopBrowserCookies.kt and Innertube's signing), so both apps accept the same things the same way

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

use base64::Engine;
use ring::digest;
use serde::{Deserialize, Serialize};

/// the cookies whose value signs a request; a jar without one is signed out
pub const SIGNING_COOKIES: [&str; 3] = ["SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID"];

pub const MUSIC_ORIGIN: &str = "https://music.youtube.com";

/// a signed-in session: the cookie header, and which account in the jar (`X-Goog-AuthUser`)
#[derive(Clone, Debug, Default, Serialize, Deserialize, PartialEq)]
pub struct Session {
    pub cookie: String,
    #[serde(default)]
    pub auth_user: u32,
    /// where it came from, for the settings row: "Firefox · default-release", "Pasted"
    #[serde(default)]
    pub source: String,
}

impl Session {
    pub fn is_signed_in(&self) -> bool {
        has_signing_secret(&self.cookie)
    }
}

/// whether a jar can actually sign a request
pub fn has_signing_secret(cookie: &str) -> bool {
    cookie.split(';').any(|entry| {
        let (name, value) = entry.split_once('=').unwrap_or((entry, ""));
        SIGNING_COOKIES.contains(&name.trim()) && !value.trim().is_empty()
    })
}

/// the value google's hash is made from: the plain sapisid first, then the third- and first-party forms
pub fn sapisid_from(cookie: &str) -> Option<String> {
    let jar: BTreeMap<String, String> = cookie
        .split(';')
        .filter_map(|e| {
            let (n, v) = e.split_once('=')?;
            let (n, v) = (n.trim(), v.trim());
            (!n.is_empty() && !v.is_empty()).then(|| (n.to_string(), v.to_string()))
        })
        .collect();
    SIGNING_COOKIES.iter().find_map(|n| jar.get(*n).cloned())
}

/// `SAPISIDHASH <ts>_<sha1(ts sapisid origin)>`, exactly as the phone and the web client send it
pub fn sapisid_hash(sapisid: &str, origin: &str, timestamp: u64) -> String {
    let d = digest::digest(&digest::SHA1_FOR_LEGACY_USE_ONLY, format!("{timestamp} {sapisid} {origin}").as_bytes());
    let hex: String = d.as_ref().iter().map(|b| format!("{b:02x}")).collect();
    format!("SAPISIDHASH {timestamp}_{hex}")
}

/// the headers a signed music.youtube.com request carries, or nothing for a signed-out session
pub fn signed_headers(session: &Session, now_secs: u64) -> Vec<(&'static str, String)> {
    let Some(sapisid) = sapisid_from(&session.cookie) else { return Vec::new() };
    vec![
        ("Cookie", session.cookie.clone()),
        ("Authorization", sapisid_hash(&sapisid, MUSIC_ORIGIN, now_secs)),
        ("X-Goog-AuthUser", session.auth_user.to_string()),
        ("Origin", MUSIC_ORIGIN.to_string()),
    ]
}

/// the account a signed request was answered for, read from `account/account_menu`
#[derive(Clone, Debug, Default, PartialEq)]
pub struct AccountInfo {
    pub name: String,
    pub handle: Option<String>,
    pub photo: Option<String>,
}

pub fn parse_account_menu(menu: &super::json::Json) -> Option<AccountInfo> {
    let header = menu
        .get("actions")
        .first()
        .get("openPopupAction")
        .get("popup")
        .get("multiPageMenuRenderer")
        .get("header")
        .get("activeAccountHeaderRenderer");
    let name = header.get("accountName").get("runs").first().get("text").string().filter(|n| !n.trim().is_empty())?;
    let handle = header.get("channelHandle").get("runs").first().get("text").string();
    let photo = header.get("accountPhoto").get("thumbnails").last().get("url").string();
    Some(AccountInfo { name, handle, photo })
}

// ---- pasted cookies ---------------------------------------------------------------------------------------

/// a usable youtube music cookie header from anything a browser lets you copy, or none
pub fn extract_youtube_cookie(raw: &str) -> Option<String> {
    let text = raw.trim();
    if text.is_empty() {
        return None;
    }
    let parsed = parse_cookie_entries(text);
    if !parsed.is_empty() {
        let joined = join(&parsed);
        if has_signing_secret(&joined) {
            return Some(joined);
        }
    }
    let cleaned = text.trim_start_matches("Cookie:").trim_start_matches("cookie:").trim();
    has_signing_secret(cleaned).then(|| cleaned.to_string())
}

fn join(entries: &[(String, String)]) -> String {
    entries.iter().map(|(n, v)| format!("{n}={v}")).collect::<Vec<_>>().join("; ")
}

fn put(out: &mut Vec<(String, String)>, name: &str, value: &str) {
    if let Some(slot) = out.iter_mut().find(|(n, _)| n == name) {
        slot.1 = value.to_string();
    } else {
        out.push((name.to_string(), value.to_string()));
    }
}

/// name/value pairs from any common copy format: cookie-editor json, powershell, curl and fetch headers,
/// netscape cookies.txt, a devtools cookies table, or a plain `a=b; c=d` header
pub fn parse_cookie_entries(raw: &str) -> Vec<(String, String)> {
    let mut out: Vec<(String, String)> = Vec::new();
    // windows cmd curl escapes with carets
    let unescaped = if raw.contains("^\"") || raw.contains("^\n") || raw.contains("^\r\n") {
        raw.replace("^\r\n", " ")
            .replace("^\n", " ")
            .replace("^\"", "\"")
            .replace("^'", "'")
            .replace("^;", ";")
            .replace("^=", "=")
            .replace("^&", "&")
            .replace("^%", "%")
    } else {
        raw.to_string()
    };

    // 1. cookie-editor / editthiscookie json
    if unescaped.trim_start().starts_with('[') {
        if let Ok(serde_json::Value::Array(items)) = serde_json::from_str::<serde_json::Value>(&unescaped) {
            for item in items {
                let name = item.get("name").and_then(|v| v.as_str()).unwrap_or("").trim().to_string();
                let value = item.get("value").and_then(|v| v.as_str()).unwrap_or("").trim().to_string();
                if !name.is_empty() && !value.is_empty() {
                    put(&mut out, &name, &value);
                }
            }
            if !out.is_empty() {
                return out;
            }
        }
    }

    // 2. powershell System.Net.Cookie("name", "value", ...)
    let ps = regex::Regex::new(r#"System\.Net\.Cookie\(\s*["']([^"']+)["']\s*,\s*["']([^"']*)["']"#).unwrap();
    for m in ps.captures_iter(&unescaped) {
        let (k, v) = (m[1].trim(), m[2].trim());
        if !k.is_empty() && !v.is_empty() {
            put(&mut out, k, v);
        }
    }
    if !out.is_empty() {
        return out;
    }

    // 3. curl -H 'cookie: ...', -b '...', --cookie, fetch "cookie": "...", or a Cookie: header line
    let patterns = [
        r#"(?i)(?:-H|--header)\s+['"]cookie\s*:\s*([^'"]+)['"]"#,
        r#"(?i)(?:-b|--cookie)\s+['"]([^'"]+)['"]"#,
        r#"(?i)["']cookie["']\s*:\s*["']([^"']+)["']"#,
        r#"(?im)^\s*cookie\s*:\s*(.+)$"#,
    ];
    for p in patterns {
        let re = regex::Regex::new(p).unwrap();
        for m in re.captures_iter(&unescaped) {
            collect_semicolon_pairs(&m[1], &mut out);
        }
    }
    if !out.is_empty() {
        return out;
    }

    // 4. tab separated: netscape cookies.txt (7 columns) or a devtools cookies table copy
    let lines: Vec<&str> = unescaped.lines().map(str::trim).filter(|l| !l.is_empty() && !l.starts_with('#')).collect();
    if lines.iter().any(|l| l.contains('\t')) {
        for line in &lines {
            let cols: Vec<&str> = line.split('\t').collect();
            if cols.len() >= 7 && (cols[1].eq_ignore_ascii_case("TRUE") || cols[1].eq_ignore_ascii_case("FALSE")) {
                let (n, v) = (cols[5].trim(), cols[6].trim());
                if !n.is_empty() && !v.is_empty() {
                    put(&mut out, n, v);
                }
            } else if cols.len() >= 2 {
                let (n, v) = (cols[0].trim(), cols[1].trim());
                if !n.is_empty() && !n.contains(' ') && !v.is_empty() && !n.eq_ignore_ascii_case("name") {
                    put(&mut out, n, v);
                }
            }
        }
        if !out.is_empty() {
            return out;
        }
    }

    // 5. a plain header
    let plain = unescaped.trim();
    let plain = plain.strip_prefix("Cookie:").or_else(|| plain.strip_prefix("cookie:")).unwrap_or(plain).trim();
    collect_semicolon_pairs(plain, &mut out);
    out
}

fn collect_semicolon_pairs(header: &str, out: &mut Vec<(String, String)>) {
    for part in header.split(';') {
        let t = part.trim();
        if let Some(eq) = t.find('=') {
            if eq == 0 {
                continue;
            }
            let (n, v) = (t[..eq].trim(), t[eq + 1..].trim());
            if !n.is_empty() && !n.contains(' ') && !n.contains('\n') && !v.is_empty() {
                put(out, n, v);
            }
        }
    }
}

// ---- reading a browser's cookies --------------------------------------------------------------------------

#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Family {
    Firefox,
    Chromium,
}

#[derive(Clone, Debug)]
pub struct BrowserProfile {
    pub browser: String,
    pub profile: String,
    pub family: Family,
    pub database: PathBuf,
    /// the keychain service (macos) or keyring application name (linux) the browser files its key under
    pub secret_attribute: Option<String>,
    /// chromium's Local State, which holds the windows key and the profiles' display names
    pub local_state: Option<PathBuf>,
}

impl BrowserProfile {
    pub fn label(&self) -> String {
        format!("{} · {}", self.browser, self.profile)
    }
}

#[derive(Debug, PartialEq)]
pub enum ReadResult {
    Session(String),
    SignedOut,
    Unavailable(String),
}

const FALLBACK_PASSWORD: &[u8] = b"peanuts";
const SALT: &[u8] = b"saltysalt";
const PREFIX_BYTES: usize = 3;
const GCM_NONCE_BYTES: usize = 12;
const GCM_TAG_BYTES: usize = 16;
const HIDDEN_CHROMIUM_PROFILES: [&str; 2] = ["Guest Profile", "System Profile"];

/// every browser profile on this computer that keeps a cookie store, sorted by label
pub fn browser_profiles() -> Vec<BrowserProfile> {
    let Some(home) = dirs::home_dir() else { return Vec::new() };
    let mut out = Vec::new();
    for (name, root) in firefox_roots(&home) {
        let Ok(entries) = std::fs::read_dir(&root) else { continue };
        for e in entries.flatten() {
            let db = e.path().join("cookies.sqlite");
            if db.is_file() {
                out.push(BrowserProfile {
                    browser: name.to_string(),
                    profile: e.file_name().to_string_lossy().to_string(),
                    family: Family::Firefox,
                    database: db,
                    secret_attribute: None,
                    local_state: None,
                });
            }
        }
    }
    for (name, root, attribute) in chromium_roots(&home) {
        let Ok(entries) = std::fs::read_dir(&root) else { continue };
        let local_state = Some(root.join("Local State")).filter(|p| p.is_file());
        let names = local_state.as_ref().and_then(|p| std::fs::read_to_string(p).ok()).map(|s| chromium_profile_names(&s)).unwrap_or_default();
        for e in entries.flatten() {
            let id = e.file_name().to_string_lossy().to_string();
            if HIDDEN_CHROMIUM_PROFILES.contains(&id.as_str()) {
                continue;
            }
            let dir = e.path();
            let db = [dir.join("Network").join("Cookies"), dir.join("Cookies")].into_iter().find(|p| p.is_file());
            if let Some(db) = db {
                out.push(BrowserProfile {
                    browser: name.to_string(),
                    profile: names.get(&id).cloned().unwrap_or(id),
                    family: Family::Chromium,
                    database: db,
                    secret_attribute: attribute.map(str::to_string),
                    local_state: local_state.clone(),
                });
            }
        }
    }
    out.sort_by_key(|p| p.label());
    out
}

/// chrome files profiles under ids such as `Profile 6`; Local State has their names
pub fn chromium_profile_names(state: &str) -> BTreeMap<String, String> {
    let mut out = BTreeMap::new();
    let Ok(v) = serde_json::from_str::<serde_json::Value>(state) else { return out };
    if let Some(cache) = v.pointer("/profile/info_cache").and_then(|c| c.as_object()) {
        for (id, details) in cache {
            if let Some(name) = details.get("name").and_then(|n| n.as_str()).map(str::trim).filter(|n| !n.is_empty()) {
                out.insert(id.clone(), name.to_string());
            }
        }
    }
    out
}

/// a profile's youtube cookies as a header, read from a copy so a running browser's lock doesn't matter
pub fn read_profile(profile: &BrowserProfile) -> ReadResult {
    // each read gets its own copy, so two at once don't overwrite each other
    static READS: std::sync::atomic::AtomicU64 = std::sync::atomic::AtomicU64::new(0);
    let n = READS.fetch_add(1, std::sync::atomic::Ordering::Relaxed);
    let copy = std::env::temp_dir().join(format!("sonara-cookies-{}-{n}.sqlite", std::process::id()));
    if std::fs::copy(&profile.database, &copy).is_err() {
        return ReadResult::Unavailable("its cookie store couldn't be read".into());
    }
    let result = match profile.family {
        Family::Firefox => read_firefox(&copy),
        Family::Chromium => read_chromium(&copy, profile),
    };
    let _ = std::fs::remove_file(&copy);
    match result {
        ReadResult::Session(jar) if !has_signing_secret(&jar) => ReadResult::SignedOut,
        other => other,
    }
}

fn read_firefox(db: &Path) -> ReadResult {
    let Ok(conn) = rusqlite::Connection::open(db) else { return ReadResult::Unavailable("its cookie store couldn't be opened".into()) };
    let Ok(mut st) = conn.prepare("SELECT name, value FROM moz_cookies WHERE host LIKE '%youtube.com'") else {
        return ReadResult::Unavailable("its cookie store isn't one Sonara knows".into());
    };
    let mut out = Vec::new();
    if let Ok(rows) = st.query_map([], |r| Ok((r.get::<_, String>(0)?, r.get::<_, String>(1)?))) {
        for (n, v) in rows.flatten() {
            if !v.trim().is_empty() {
                put(&mut out, &n, &v);
            }
        }
    }
    ReadResult::Session(join(&out))
}

fn read_chromium(db: &Path, profile: &BrowserProfile) -> ReadResult {
    let keys = ChromiumKeys::for_profile(profile);
    let Ok(conn) = rusqlite::Connection::open(db) else { return ReadResult::Unavailable("its cookie store couldn't be opened".into()) };
    let Ok(mut st) = conn.prepare("SELECT host_key, name, value, encrypted_value FROM cookies WHERE host_key LIKE '%youtube.com'") else {
        return ReadResult::Unavailable("its cookie store isn't one Sonara knows".into());
    };
    let mut out = Vec::new();
    let mut undecipherable = 0;
    let mut app_bound_signing = false;
    if let Ok(rows) = st.query_map([], |r| {
        Ok((r.get::<_, String>(0)?, r.get::<_, String>(1)?, r.get::<_, Option<String>>(2)?, r.get::<_, Option<Vec<u8>>>(3)?))
    }) {
        for (host, name, plain, sealed) in rows.flatten() {
            let value = match (plain.filter(|p| !p.trim().is_empty()), sealed) {
                (Some(p), _) => Some(p),
                (None, Some(s)) if !s.is_empty() => {
                    let v = keys.decrypt(&s, &host);
                    if v.is_none() {
                        undecipherable += 1;
                    }
                    if SIGNING_COOKIES.contains(&name.as_str()) && s.starts_with(b"v20") {
                        app_bound_signing = true;
                    }
                    v
                }
                _ => None,
            };
            if let Some(v) = value.filter(|v| !v.trim().is_empty()) {
                put(&mut out, &name, &v);
            }
        }
    }
    let jar = join(&out);
    if !has_signing_secret(&jar) && app_bound_signing {
        return ReadResult::Unavailable(
            "its YouTube sign-in is locked by Windows App-Bound Encryption. Use a signed-in Firefox profile, or paste the Cookie or cURL instead".into(),
        );
    }
    if out.is_empty() && undecipherable > 0 {
        return ReadResult::Unavailable("its cookies are encrypted with a key Sonara can't reach".into());
    }
    ReadResult::Session(jar)
}

/// the keys one chromium profile's cookies are sealed with on this platform
struct ChromiumKeys {
    linux_keyring: Option<Vec<u8>>,
    mac_password: Option<Vec<u8>>,
    windows_key: Option<Vec<u8>>,
}

impl ChromiumKeys {
    fn for_profile(profile: &BrowserProfile) -> Self {
        let attribute = profile.secret_attribute.as_deref();
        Self {
            linux_keyring: if cfg!(all(unix, not(target_os = "macos"))) { attribute.and_then(linux_keyring_password) } else { None },
            mac_password: if cfg!(target_os = "macos") { attribute.and_then(mac_keychain_password) } else { None },
            windows_key: if cfg!(windows) { profile.local_state.as_deref().and_then(windows_master_key) } else { None },
        }
    }

    fn decrypt(&self, sealed: &[u8], host: &str) -> Option<String> {
        if cfg!(windows) {
            decrypt_windows(sealed, self.windows_key.as_deref(), host)
        } else if cfg!(target_os = "macos") {
            decrypt_cbc(sealed, host, self.mac_password.as_deref()?, 1003, b"v10", b"v10")
        } else {
            let version = sealed.get(..PREFIX_BYTES)?;
            let password: &[u8] = match version {
                b"v10" => FALLBACK_PASSWORD,
                b"v11" => self.linux_keyring.as_deref()?,
                _ => return None,
            };
            decrypt_cbc(sealed, host, password, 1, b"v10", b"v11")
        }
    }
}

/// chromium's aes-128-cbc format (linux and macos): pbkdf2-sha1 over "saltysalt", an iv of sixteen spaces
fn decrypt_cbc(sealed: &[u8], host: &str, password: &[u8], iterations: u32, a: &[u8], b: &[u8]) -> Option<String> {
    use aes::cipher::{block_padding::Pkcs7, BlockDecryptMut, KeyIvInit};
    if sealed.len() <= PREFIX_BYTES || !(sealed.starts_with(a) || sealed.starts_with(b)) {
        return None;
    }
    let key = cbc_key(password, iterations);
    let iv = [b' '; 16];
    let mut buf = sealed[PREFIX_BYTES..].to_vec();
    let plain = cbc::Decryptor::<aes::Aes128>::new(&key.into(), &iv.into()).decrypt_padded_mut::<Pkcs7>(&mut buf).ok()?;
    String::from_utf8(strip_host_digest(plain, host).to_vec()).ok()
}

pub(crate) fn cbc_key(password: &[u8], iterations: u32) -> [u8; 16] {
    let mut key = [0u8; 16];
    ring::pbkdf2::derive(ring::pbkdf2::PBKDF2_HMAC_SHA1, std::num::NonZeroU32::new(iterations).unwrap(), SALT, password, &mut key);
    key
}

/// chromium's windows format: v10/v11 aes-256-gcm under the dpapi-unwrapped browser key, older values dpapi alone
fn decrypt_windows(sealed: &[u8], master_key: Option<&[u8]>, host: &str) -> Option<String> {
    if !(sealed.starts_with(b"v10") || sealed.starts_with(b"v11")) {
        let plain = dpapi_unprotect(sealed)?;
        return String::from_utf8(strip_host_digest(&plain, host).to_vec()).ok();
    }
    let key = master_key?;
    if sealed.len() <= PREFIX_BYTES + GCM_NONCE_BYTES + GCM_TAG_BYTES {
        return None;
    }
    let plain = decrypt_gcm(key, &sealed[PREFIX_BYTES..PREFIX_BYTES + GCM_NONCE_BYTES], &sealed[PREFIX_BYTES + GCM_NONCE_BYTES..])?;
    String::from_utf8(strip_host_digest(&plain, host).to_vec()).ok()
}

pub(crate) fn decrypt_gcm(key: &[u8], nonce: &[u8], body_and_tag: &[u8]) -> Option<Vec<u8>> {
    use ring::aead::{Aad, LessSafeKey, Nonce, UnboundKey, AES_256_GCM};
    let key = LessSafeKey::new(UnboundKey::new(&AES_256_GCM, key).ok()?);
    let nonce = Nonce::try_assume_unique_for_key(nonce).ok()?;
    let mut buf = body_and_tag.to_vec();
    let plain = key.open_in_place(nonce, Aad::empty(), &mut buf).ok()?;
    Some(plain.to_vec())
}

/// cookie databases at schema 24 and later bind each value to its host with a sha-256 prefix
pub(crate) fn strip_host_digest<'a>(plain: &'a [u8], host: &str) -> &'a [u8] {
    if host.trim().is_empty() {
        return plain;
    }
    let hashed = digest::digest(&digest::SHA256, host.as_bytes());
    if plain.len() > hashed.as_ref().len() && &plain[..hashed.as_ref().len()] == hashed.as_ref() {
        &plain[hashed.as_ref().len()..]
    } else {
        plain
    }
}

fn windows_master_key(local_state: &Path) -> Option<Vec<u8>> {
    let state: serde_json::Value = serde_json::from_str(&std::fs::read_to_string(local_state).ok()?).ok()?;
    let encoded = state.pointer("/os_crypt/encrypted_key")?.as_str()?;
    let wrapped = base64::engine::general_purpose::STANDARD.decode(encoded).ok()?;
    let rest = wrapped.strip_prefix(b"DPAPI")?;
    dpapi_unprotect(rest)
}

#[cfg(windows)]
fn dpapi_unprotect(data: &[u8]) -> Option<Vec<u8>> {
    use windows_sys::Win32::Foundation::LocalFree;
    use windows_sys::Win32::Security::Cryptography::{CryptUnprotectData, CRYPT_INTEGER_BLOB};
    let mut input = CRYPT_INTEGER_BLOB { cbData: data.len() as u32, pbData: data.as_ptr() as *mut u8 };
    let mut output = CRYPT_INTEGER_BLOB { cbData: 0, pbData: std::ptr::null_mut() };
    // safety: input points at live bytes for the call, and the output buffer is freed with LocalFree as documented
    unsafe {
        if CryptUnprotectData(&mut input, std::ptr::null_mut(), std::ptr::null_mut(), std::ptr::null_mut(), std::ptr::null_mut(), 0, &mut output) == 0 {
            return None;
        }
        let out = std::slice::from_raw_parts(output.pbData, output.cbData as usize).to_vec();
        LocalFree(output.pbData as _);
        Some(out)
    }
}

#[cfg(not(windows))]
fn dpapi_unprotect(_data: &[u8]) -> Option<Vec<u8>> {
    None
}

fn mac_keychain_password(service: &str) -> Option<Vec<u8>> {
    let out = std::process::Command::new("security").args(["find-generic-password", "-wa", service]).output().ok()?;
    let text = String::from_utf8(out.stdout).ok()?.trim().to_string();
    (out.status.success() && !text.is_empty()).then(|| text.into_bytes())
}

// gnome keyring and kwallet both answer secret-tool, the same lookup the kotlin app makes
fn linux_keyring_password(application: &str) -> Option<Vec<u8>> {
    let out = std::process::Command::new("secret-tool").args(["lookup", "application", application]).output().ok()?;
    let text = String::from_utf8(out.stdout).ok()?.trim().to_string();
    (out.status.success() && !text.is_empty()).then(|| text.into_bytes())
}

fn firefox_roots(home: &Path) -> Vec<(&'static str, PathBuf)> {
    if cfg!(windows) {
        let roaming = std::env::var_os("APPDATA").map(PathBuf::from).unwrap_or_else(|| home.join("AppData/Roaming"));
        vec![
            ("Firefox", roaming.join("Mozilla/Firefox/Profiles")),
            ("LibreWolf", roaming.join("librewolf/Profiles")),
            ("Waterfox", roaming.join("Waterfox/Profiles")),
            ("Zen", roaming.join("zen/Profiles")),
        ]
    } else if cfg!(target_os = "macos") {
        let s = home.join("Library/Application Support");
        vec![
            ("Firefox", s.join("Firefox/Profiles")),
            ("LibreWolf", s.join("LibreWolf/Profiles")),
            ("Waterfox", s.join("Waterfox/Profiles")),
            ("Zen", s.join("zen/Profiles")),
        ]
    } else {
        [
            ("Firefox", ".mozilla/firefox"),
            ("Firefox", ".var/app/org.mozilla.firefox/.mozilla/firefox"),
            ("LibreWolf", ".librewolf"),
            ("LibreWolf", ".var/app/io.gitlab.librewolf-community/.librewolf"),
            ("Waterfox", ".waterfox"),
            ("Zen", ".zen"),
        ]
        .into_iter()
        .map(|(n, r)| (n, home.join(r)))
        .collect()
    }
}

fn chromium_roots(home: &Path) -> Vec<(&'static str, PathBuf, Option<&'static str>)> {
    if cfg!(windows) {
        let local = std::env::var_os("LOCALAPPDATA").map(PathBuf::from).unwrap_or_else(|| home.join("AppData/Local"));
        vec![
            ("Chrome", local.join("Google/Chrome/User Data"), None),
            ("Chromium", local.join("Chromium/User Data"), None),
            ("Edge", local.join("Microsoft/Edge/User Data"), None),
            ("Brave", local.join("BraveSoftware/Brave-Browser/User Data"), None),
            ("Vivaldi", local.join("Vivaldi/User Data"), None),
        ]
    } else if cfg!(target_os = "macos") {
        let s = home.join("Library/Application Support");
        vec![
            ("Chrome", s.join("Google/Chrome"), Some("Chrome Safe Storage")),
            ("Chromium", s.join("Chromium"), Some("Chromium Safe Storage")),
            ("Brave", s.join("BraveSoftware/Brave-Browser"), Some("Brave Safe Storage")),
            ("Edge", s.join("Microsoft Edge"), Some("Microsoft Edge Safe Storage")),
            ("Arc", s.join("Arc/User Data"), Some("Arc Safe Storage")),
            ("Vivaldi", s.join("Vivaldi"), Some("Vivaldi Safe Storage")),
        ]
    } else {
        [
            ("Chrome", ".config/google-chrome", "chrome"),
            ("Chrome", ".var/app/com.google.Chrome/config/google-chrome", "chrome"),
            ("Chromium", ".config/chromium", "chromium"),
            ("Chromium", ".var/app/org.chromium.Chromium/config/chromium", "chromium"),
            ("Brave", ".config/BraveSoftware/Brave-Browser", "brave"),
            ("Brave", ".var/app/com.brave.Browser/config/BraveSoftware/Brave-Browser", "brave"),
            ("Vivaldi", ".config/vivaldi", "vivaldi"),
            ("Edge", ".config/microsoft-edge", "chrome"),
            ("Opera", ".config/opera", "chromium"),
        ]
        .into_iter()
        .map(|(n, r, a)| (n, home.join(r), Some(a)))
        .collect()
    }
}

// ---- the saved session ------------------------------------------------------------------------------------

fn session_path() -> PathBuf {
    crate::profiles::active_data_dir().join("youtube_session.json")
}

/// the session saved for the active profile, if it still signs
pub fn load_session() -> Option<Session> {
    let s: Session = serde_json::from_str(&std::fs::read_to_string(session_path()).ok()?).ok()?;
    s.is_signed_in().then_some(s)
}

/// saves the session where only this user can read it
pub fn save_session(session: &Session) -> Result<(), String> {
    let path = session_path();
    if let Some(dir) = path.parent() {
        std::fs::create_dir_all(dir).map_err(|e| e.to_string())?;
    }
    std::fs::write(&path, serde_json::to_vec(session).map_err(|e| e.to_string())?).map_err(|e| e.to_string())?;
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        let _ = std::fs::set_permissions(&path, std::fs::Permissions::from_mode(0o600));
    }
    Ok(())
}

pub fn forget_session() {
    let _ = std::fs::remove_file(session_path());
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn signing_needs_a_sapisid() {
        assert!(has_signing_secret("SAPISID=abc; HSID=x"));
        assert!(has_signing_secret("__Secure-3PAPISID=abc"));
        assert!(!has_signing_secret("HSID=x; SID=y"));
        assert!(!has_signing_secret("SAPISID="));
    }

    #[test]
    fn the_hash_matches_googles_scheme() {
        // sha1("1700000000 abc https://music.youtube.com")
        let h = sapisid_hash("abc", MUSIC_ORIGIN, 1_700_000_000);
        let d = digest::digest(&digest::SHA1_FOR_LEGACY_USE_ONLY, b"1700000000 abc https://music.youtube.com");
        let hex: String = d.as_ref().iter().map(|b| format!("{b:02x}")).collect();
        assert_eq!(h, format!("SAPISIDHASH 1700000000_{hex}"));
    }

    #[test]
    fn signed_headers_carry_cookie_hash_and_account() {
        let s = Session { cookie: "SAPISID=abc; SID=s".into(), auth_user: 1, source: String::new() };
        let h = signed_headers(&s, 1);
        assert!(h.iter().any(|(k, v)| *k == "Authorization" && v.starts_with("SAPISIDHASH 1_")));
        assert!(h.iter().any(|(k, v)| *k == "X-Goog-AuthUser" && v == "1"));
        assert!(signed_headers(&Session::default(), 1).is_empty());
    }

    #[test]
    fn pasted_formats_all_give_the_jar() {
        let want = Some("SAPISID=abc; SID=def".to_string());
        assert_eq!(extract_youtube_cookie("SAPISID=abc; SID=def"), want);
        assert_eq!(extract_youtube_cookie("Cookie: SAPISID=abc; SID=def"), want);
        assert_eq!(extract_youtube_cookie("curl 'https://music.youtube.com/' -H 'cookie: SAPISID=abc; SID=def' -H 'x: y'"), want);
        assert_eq!(extract_youtube_cookie("curl ^\"https://x^\" -H ^\"cookie: SAPISID=abc; SID=def^\""), want);
        assert_eq!(extract_youtube_cookie(r#"fetch("x", {"headers": {"cookie": "SAPISID=abc; SID=def"}})"#), want);
        assert_eq!(extract_youtube_cookie(r#"[{"name":"SAPISID","value":"abc"},{"name":"SID","value":"def"}]"#), want);
        assert_eq!(extract_youtube_cookie(r#"$session.Cookies.Add((New-Object System.Net.Cookie("SAPISID", "abc", "/", ".youtube.com")))
$session.Cookies.Add((New-Object System.Net.Cookie("SID", "def", "/", ".youtube.com")))"#), want);
        assert_eq!(extract_youtube_cookie(".youtube.com\tTRUE\t/\tTRUE\t0\tSAPISID\tabc\n.youtube.com\tTRUE\t/\tTRUE\t0\tSID\tdef"), want);
        assert_eq!(extract_youtube_cookie("Name\tValue\tDomain\nSAPISID\tabc\t.youtube.com\nSID\tdef\t.youtube.com"), want);
        assert_eq!(extract_youtube_cookie("HSID=x; SID=y"), None);
    }

    #[test]
    fn the_account_menu_names_the_account() {
        let menu = super::super::json::Json::from_str(r#"{"actions":[{"openPopupAction":{"popup":{"multiPageMenuRenderer":{"header":{"activeAccountHeaderRenderer":{
            "accountName":{"runs":[{"text":"Pranav"}]},"channelHandle":{"runs":[{"text":"@pranav"}]},
            "accountPhoto":{"thumbnails":[{"url":"s88"},{"url":"s176"}]}}}}}}}]}"#).unwrap();
        let info = parse_account_menu(&menu).unwrap();
        assert_eq!(info.name, "Pranav");
        assert_eq!(info.handle.as_deref(), Some("@pranav"));
        assert_eq!(info.photo.as_deref(), Some("s176"));
        assert_eq!(parse_account_menu(&super::super::json::Json::from_str("{}").unwrap()), None);
    }

    #[test]
    fn chromium_profile_names_come_from_local_state() {
        let names = chromium_profile_names(r#"{"profile":{"info_cache":{"Default":{"name":"Me"},"Profile 6":{"name":" Work "}}}}"#);
        assert_eq!(names.get("Default").map(String::as_str), Some("Me"));
        assert_eq!(names.get("Profile 6").map(String::as_str), Some("Work"));
    }

    #[test]
    fn linux_v10_cookies_decrypt_with_chromiums_fixed_key() {
        use aes::cipher::{block_padding::Pkcs7, BlockEncryptMut, KeyIvInit};
        let key = cbc_key(FALLBACK_PASSWORD, 1);
        let host = ".youtube.com";
        // schema 24+: sha256(host) then the value
        let mut plain = digest::digest(&digest::SHA256, host.as_bytes()).as_ref().to_vec();
        plain.extend_from_slice(b"secret-value");
        let sealed_body = cbc::Encryptor::<aes::Aes128>::new(&key.into(), &[b' '; 16].into()).encrypt_padded_vec_mut::<Pkcs7>(&plain);
        let mut sealed = b"v10".to_vec();
        sealed.extend_from_slice(&sealed_body);
        assert_eq!(decrypt_cbc(&sealed, host, FALLBACK_PASSWORD, 1, b"v10", b"v11").as_deref(), Some("secret-value"));
    }

    fn scratch(name: &str) -> PathBuf {
        let dir = std::env::temp_dir().join(format!("sonara-account-test-{}-{name}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        dir
    }

    #[test]
    fn a_firefox_profile_reads_into_a_jar() {
        let dir = scratch("ff");
        let db = dir.join("cookies.sqlite");
        let conn = rusqlite::Connection::open(&db).unwrap();
        conn.execute_batch(
            "CREATE TABLE moz_cookies (name TEXT, value TEXT, host TEXT);
             INSERT INTO moz_cookies VALUES ('SAPISID','abc','.youtube.com'), ('SID','def','.youtube.com'), ('NID','x','.google.com');",
        )
        .unwrap();
        drop(conn);
        let profile = BrowserProfile { browser: "Firefox".into(), profile: "p".into(), family: Family::Firefox, database: db, secret_attribute: None, local_state: None };
        assert_eq!(read_profile(&profile), ReadResult::Session("SAPISID=abc; SID=def".into()));
        let _ = std::fs::remove_dir_all(dir);
    }

    #[test]
    fn a_signed_out_firefox_profile_says_so() {
        let dir = scratch("ff-out");
        let db = dir.join("cookies.sqlite");
        let conn = rusqlite::Connection::open(&db).unwrap();
        conn.execute_batch("CREATE TABLE moz_cookies (name TEXT, value TEXT, host TEXT); INSERT INTO moz_cookies VALUES ('YSC','y','.youtube.com');").unwrap();
        drop(conn);
        let profile = BrowserProfile { browser: "Firefox".into(), profile: "p".into(), family: Family::Firefox, database: db, secret_attribute: None, local_state: None };
        assert_eq!(read_profile(&profile), ReadResult::SignedOut);
        let _ = std::fs::remove_dir_all(dir);
    }

    #[cfg(all(unix, not(target_os = "macos")))]
    #[test]
    fn a_linux_chromium_profile_decrypts_its_v10_cookies() {
        use aes::cipher::{block_padding::Pkcs7, BlockEncryptMut, KeyIvInit};
        let dir = scratch("cr");
        let db = dir.join("Cookies");
        let key = cbc_key(FALLBACK_PASSWORD, 1);
        let mut sealed = b"v10".to_vec();
        sealed.extend(cbc::Encryptor::<aes::Aes128>::new(&key.into(), &[b' '; 16].into()).encrypt_padded_vec_mut::<Pkcs7>(b"abc"));
        let conn = rusqlite::Connection::open(&db).unwrap();
        conn.execute_batch("CREATE TABLE cookies (host_key TEXT, name TEXT, value TEXT, encrypted_value BLOB);").unwrap();
        conn.execute("INSERT INTO cookies VALUES ('.youtube.com', 'SAPISID', '', ?1)", [&sealed]).unwrap();
        conn.execute("INSERT INTO cookies VALUES ('.youtube.com', 'PREF', 'f6=40000000', NULL)", []).unwrap();
        drop(conn);
        // no keyring entry is needed for v10, so no secret attribute
        let profile = BrowserProfile { browser: "Chromium".into(), profile: "Default".into(), family: Family::Chromium, database: db, secret_attribute: None, local_state: None };
        assert_eq!(read_profile(&profile), ReadResult::Session("SAPISID=abc; PREF=f6=40000000".into()));
        let _ = std::fs::remove_dir_all(dir);
    }

    #[test]
    fn windows_gcm_cookies_decrypt_with_the_browser_key() {
        use ring::aead::{Aad, LessSafeKey, Nonce, UnboundKey, AES_256_GCM};
        let key = [7u8; 32];
        let nonce = [3u8; 12];
        let sealing = LessSafeKey::new(UnboundKey::new(&AES_256_GCM, &key).unwrap());
        let mut body = b"hello".to_vec();
        sealing.seal_in_place_append_tag(Nonce::assume_unique_for_key(nonce), Aad::empty(), &mut body).unwrap();
        assert_eq!(decrypt_gcm(&key, &nonce, &body).as_deref(), Some(&b"hello"[..]));
        let mut sealed = b"v10".to_vec();
        sealed.extend_from_slice(&nonce);
        sealed.extend_from_slice(&body);
        assert_eq!(decrypt_windows(&sealed, Some(&key), "").as_deref(), Some("hello"));
    }
}
