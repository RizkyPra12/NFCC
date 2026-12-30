use flate2::read::GzDecoder;
use std::io::Read;
use std::net::{IpAddr, Ipv4Addr, Ipv6Addr};

/// Linear-time HTML OpenGraph scanner (no regex, immune to ReDoS on untrusted pages).
/// Returns `(og_title_or_title, og_description, og_image)`.
pub fn parse_open_graph_html(html_bytes: &[u8]) -> (String, String, String) {
    let text = String::from_utf8_lossy(html_bytes);
    let bytes = text.as_bytes();
    let lower = text.to_ascii_lowercase();
    let lower_bytes = lower.as_bytes();

    let mut og_title = String::new();
    let mut og_desc = String::new();
    let mut og_image = String::new();
    let mut fallback_title = String::new();

    let mut i = 0;
    while i < bytes.len() {
        let Some(rel_lt) = lower_bytes[i..].iter().position(|&b| b == b'<') else {
            break;
        };
        let lt = i + rel_lt;
        let rest = &lower[lt + 1..];

        if rest.starts_with("meta")
            && rest
                .as_bytes()
                .get(4)
                .map(|b| b.is_ascii_whitespace() || *b == b'>' || *b == b'/')
                .unwrap_or(false)
        {
            if let Some(gt_rel) = find_tag_end(&bytes[lt..]) {
                let tag_raw = &text[lt..lt + gt_rel + 1];
                let prop = extract_attr(tag_raw, "property")
                    .or_else(|| extract_attr(tag_raw, "name"));
                let content = extract_attr(tag_raw, "content");
                if let (Some(p), Some(c)) = (prop, content) {
                    let pl = p.to_ascii_lowercase();
                    if pl == "og:title" && og_title.is_empty() {
                        og_title = decode_html_entities(&c);
                    } else if pl == "og:description" && og_desc.is_empty() {
                        og_desc = decode_html_entities(&c);
                    } else if pl == "og:image" && og_image.is_empty() {
                        og_image = decode_html_entities(&c);
                    }
                }
                i = lt + gt_rel + 1;
                continue;
            }
        } else if rest.starts_with("title")
            && rest
                .as_bytes()
                .get(5)
                .map(|b| b.is_ascii_whitespace() || *b == b'>')
                .unwrap_or(false)
            && fallback_title.is_empty()
        {
            if let Some(gt_rel) = bytes[lt..].iter().position(|&b| b == b'>') {
                let start = lt + gt_rel + 1;
                if let Some(end_rel) = lower[start..].find("</title") {
                    fallback_title = decode_html_entities(&text[start..start + end_rel]);
                    i = start + end_rel + 7;
                    continue;
                }
            }
        }

        i = lt + 1;
    }

    let title = if !og_title.is_empty() {
        og_title
    } else {
        fallback_title
    };

    (
        truncate_chars(&title, 140),
        truncate_chars(&og_desc, 220),
        truncate_chars(&og_image, 300),
    )
}

fn truncate_chars(s: &str, max_chars: usize) -> String {
    s.chars().take(max_chars).collect()
}

fn find_tag_end(slice: &[u8]) -> Option<usize> {
    let mut quote: Option<u8> = None;
    for (idx, &b) in slice.iter().enumerate() {
        match quote {
            Some(q) if b == q => quote = None,
            Some(_) => {}
            None => {
                if b == b'"' || b == b'\'' {
                    quote = Some(b);
                } else if b == b'>' {
                    return Some(idx);
                }
            }
        }
    }
    None
}

fn extract_attr(tag: &str, target_name: &str) -> Option<String> {
    let bytes = tag.as_bytes();
    let mut i = 1; // skip '<'
    // skip tag name
    while i < bytes.len() && !bytes[i].is_ascii_whitespace() && bytes[i] != b'>' && bytes[i] != b'/'
    {
        i += 1;
    }

    while i < bytes.len() {
        while i < bytes.len() && (bytes[i].is_ascii_whitespace() || bytes[i] == b'/') {
            i += 1;
        }
        if i >= bytes.len() || bytes[i] == b'>' {
            break;
        }
        let name_start = i;
        while i < bytes.len()
            && !bytes[i].is_ascii_whitespace()
            && bytes[i] != b'='
            && bytes[i] != b'>'
        {
            i += 1;
        }
        let attr_name = &tag[name_start..i];
        while i < bytes.len() && bytes[i].is_ascii_whitespace() {
            i += 1;
        }
        if i >= bytes.len() || bytes[i] != b'=' {
            continue;
        }
        i += 1; // skip '='
        while i < bytes.len() && bytes[i].is_ascii_whitespace() {
            i += 1;
        }
        if i >= bytes.len() {
            break;
        }
        let val = if bytes[i] == b'"' || bytes[i] == b'\'' {
            let q = bytes[i];
            i += 1;
            let v_start = i;
            while i < bytes.len() && bytes[i] != q {
                i += 1;
            }
            let v = &tag[v_start..i];
            if i < bytes.len() {
                i += 1;
            }
            v
        } else {
            let v_start = i;
            while i < bytes.len() && !bytes[i].is_ascii_whitespace() && bytes[i] != b'>' {
                i += 1;
            }
            &tag[v_start..i]
        };

        if attr_name.eq_ignore_ascii_case(target_name) {
            return Some(val.to_string());
        }
    }
    None
}

pub fn decode_html_entities(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    let mut rest = input;
    while let Some(amp) = rest.find('&') {
        out.push_str(&rest[..amp]);
        let after = &rest[amp..];
        if let Some(semi) = after.find(';') {
            if semi <= 12 {
                let entity = &after[1..semi];
                let decoded = match entity {
                    "amp" => Some('&'),
                    "lt" => Some('<'),
                    "gt" => Some('>'),
                    "quot" => Some('"'),
                    "apos" => Some('\''),
                    "nbsp" => Some(' '),
                    _ if entity.starts_with("#x") || entity.starts_with("#X") => {
                        u32::from_str_radix(&entity[2..], 16)
                            .ok()
                            .and_then(char::from_u32)
                    }
                    _ if entity.starts_with('#') => {
                        entity[1..].parse::<u32>().ok().and_then(char::from_u32)
                    }
                    _ => None,
                };
                if let Some(ch) = decoded {
                    out.push(ch);
                    rest = &after[semi + 1..];
                    continue;
                }
            }
        }
        out.push('&');
        rest = &after[1..];
    }
    out.push_str(rest);
    out.trim().to_string()
}

/// Strict SSRF host check handling IPv4, IPv6, IPv4-mapped IPv6, hex/octal/decimal integer IPs,
/// loopback, RFC1918, CGNAT, link-local, multicast, and reserved ranges.
pub fn is_disallowed_host(host: &str) -> bool {
    let normalized = host
        .trim()
        .trim_start_matches('[')
        .trim_end_matches(']')
        .trim_end_matches('.')
        .to_ascii_lowercase();

    if normalized.is_empty()
        || normalized == "localhost"
        || normalized.ends_with(".localhost")
        || normalized.ends_with(".local")
        || normalized.ends_with(".internal")
    {
        return true;
    }

    // Reject single-integer / hex / octal IPv4 representations like 0x7f000001, 2130706433, 0177.0.0.1
    if is_numeric_or_obfuscated_ipv4(&normalized) {
        return true;
    }

    if let Ok(ip) = normalized.parse::<IpAddr>() {
        return is_disallowed_ip(ip);
    }

    // Check dotted-quad with possible octal/hex octets (e.g., 0177.0.0.1 or 0x7f.0.0.1)
    let parts: Vec<&str> = normalized.split('.').collect();
    if parts.len() == 4
        && parts.iter().all(|p| {
            !p.is_empty()
                && (p.starts_with("0x")
                    || p.chars().all(|c| c.is_ascii_digit()))
        })
    {
        return true;
    }

    false
}

fn is_numeric_or_obfuscated_ipv4(s: &str) -> bool {
    if let Some(hex_part) = s.strip_prefix("0x") {
        return !hex_part.is_empty() && hex_part.chars().all(|c| c.is_ascii_hexdigit());
    }
    !s.is_empty() && s.chars().all(|c| c.is_ascii_digit())
}

fn is_disallowed_ip(ip: IpAddr) -> bool {
    match ip {
        IpAddr::V4(v4) => is_disallowed_ipv4(v4),
        IpAddr::V6(v6) => is_disallowed_ipv6(v6),
    }
}

fn is_disallowed_ipv4(v4: Ipv4Addr) -> bool {
    let o = v4.octets();
    v4.is_loopback()
        || v4.is_private()
        || v4.is_link_local()
        || v4.is_multicast()
        || v4.is_broadcast()
        || v4.is_unspecified()
        || o[0] == 0
        || (o[0] == 100 && (64..=127).contains(&o[1])) // CGNAT 100.64.0.0/10
        || (o[0] == 198 && (o[1] == 18 || o[1] == 19)) // Benchmarking 198.18.0.0/15
        || o[0] >= 240 // Reserved / Class E
}

fn is_disallowed_ipv6(v6: Ipv6Addr) -> bool {
    if let Some(mapped) = v6.to_ipv4_mapped() {
        return is_disallowed_ipv4(mapped);
    }
    let segs = v6.segments();
    v6.is_loopback()
        || v6.is_unspecified()
        || v6.is_multicast()
        || (segs[0] & 0xfe00) == 0xfc00 // Unique local fc00::/7
        || (segs[0] & 0xffc0) == 0xfe80 // Link-local fe80::/10
}

pub fn sanitize_filename(raw: &str, max_len: usize) -> String {
    let cap = if max_len == 0 { 64 } else { max_len };
    let mut out = String::with_capacity(raw.len().min(cap));
    for ch in raw.chars() {
        if out.len() >= cap {
            break;
        }
        if ch.is_ascii_alphanumeric() || ch == '_' || ch == '-' || ch == '.' {
            out.push(ch);
        } else {
            out.push('_');
        }
    }
    // Collapse path traversal sequences
    let cleaned = out.replace("..", "_");
    let trimmed = cleaned.trim_matches(|c| c == '.' || c == '_');
    if trimmed.is_empty() {
        "anon".to_string()
    } else {
        trimmed.chars().take(cap).collect()
    }
}

/// Zip-bomb-safe GZIP decompression capping output at `max_output_bytes`.
pub fn gunzip_bounded(input: &[u8], max_output_bytes: usize) -> Result<Vec<u8>, ()> {
    if max_output_bytes == 0 {
        return Err(());
    }
    let decoder = GzDecoder::new(input);
    let mut limited = decoder.take((max_output_bytes as u64).saturating_add(1));
    let mut out = Vec::new();
    limited.read_to_end(&mut out).map_err(|_| ())?;
    if out.len() > max_output_bytes {
        return Err(());
    }
    Ok(out)
}

#[cfg(test)]
mod tests {
    use super::*;
    use flate2::write::GzEncoder;
    use flate2::Compression;
    use std::io::Write;

    #[test]
    fn test_parse_open_graph_html() {
        let html = br#"<html><head>
            <title>Fallback &amp; Title</title>
            <meta content="Hello &quot;World&quot; &#39;NFCC&#39;" property="og:title" />
            <meta property='og:description' content='Desc &lt;safe&gt; &nbsp; &#x21;' />
            <meta property="og:image" content="https://example.com/pic.png" />
        </head></html>"#;
        let (t, d, img) = parse_open_graph_html(html);
        assert_eq!(t, "Hello \"World\" 'NFCC'");
        assert_eq!(d, "Desc <safe>   !");
        assert_eq!(img, "https://example.com/pic.png");
    }

    #[test]
    fn test_parse_open_graph_fallback_title() {
        let html = br#"<html><head><TITLE>Simple &amp; Clean</TITLE></head></html>"#;
        let (t, d, img) = parse_open_graph_html(html);
        assert_eq!(t, "Simple & Clean");
        assert!(d.is_empty());
        assert!(img.is_empty());
    }

    #[test]
    fn test_ssrf_is_disallowed_host() {
        assert!(is_disallowed_host("localhost"));
        assert!(is_disallowed_host("foo.local"));
        assert!(is_disallowed_host("127.0.0.1"));
        assert!(is_disallowed_host("::1"));
        assert!(is_disallowed_host("::ffff:127.0.0.1"));
        assert!(is_disallowed_host("0x7f000001"));
        assert!(is_disallowed_host("2130706433"));
        assert!(is_disallowed_host("0177.0.0.1"));
        assert!(is_disallowed_host("100.64.0.1"));
        assert!(is_disallowed_host("172.16.0.1"));
        assert!(is_disallowed_host("192.168.1.5"));
        assert!(is_disallowed_host("169.254.169.254"));
        assert!(is_disallowed_host("fc00::1"));
        assert!(!is_disallowed_host("example.com"));
        assert!(!is_disallowed_host("8.8.8.8"));
        assert!(!is_disallowed_host("1.1.1.1"));
    }

    #[test]
    fn test_sanitize_filename() {
        assert_eq!(sanitize_filename("../etc/passwd", 64), "etc_passwd");
        assert_eq!(sanitize_filename("user:123/chat\\4", 64), "user_123_chat_4");
        assert_eq!(sanitize_filename("...", 64), "anon");
    }

    #[test]
    fn test_gunzip_bounded() {
        let payload = b"hello world nfcc".repeat(20);
        let mut enc = GzEncoder::new(Vec::new(), Compression::default());
        enc.write_all(&payload).unwrap();
        let gz = enc.finish().unwrap();

        let ok = gunzip_bounded(&gz, payload.len()).unwrap();
        assert_eq!(ok, payload);

        let too_big = gunzip_bounded(&gz, payload.len() - 1);
        assert!(too_big.is_err());
    }
}
