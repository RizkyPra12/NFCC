use hmac::{Hmac, Mac};
use pbkdf2::pbkdf2_hmac;
use sha2::{Digest, Sha256};
use subtle::ConstantTimeEq;
use zeroize::Zeroizing;

type HmacSha256 = Hmac<Sha256>;

pub fn sha256_bytes(data: &[u8]) -> [u8; 32] {
    let mut hasher = Sha256::new();
    hasher.update(data);
    hasher.finalize().into()
}

pub fn sha256_hex(data: &[u8]) -> String {
    hex::encode(sha256_bytes(data))
}

pub fn hmac_sha256(key: &[u8], data: &[u8]) -> Result<[u8; 32], ()> {
    let mut mac = HmacSha256::new_from_slice(key).map_err(|_| ())?;
    mac.update(data);
    Ok(mac.finalize().into_bytes().into())
}

pub fn pbkdf2_hmac_sha256(
    password: &[u8],
    salt: &[u8],
    iterations: u32,
    key_len: usize,
) -> Result<Zeroizing<Vec<u8>>, ()> {
    if iterations == 0 || key_len == 0 || key_len > 4096 {
        return Err(());
    }
    let mut derived = Zeroizing::new(vec![0u8; key_len]);
    pbkdf2_hmac::<Sha256>(password, salt, iterations, &mut derived);
    Ok(derived)
}

/// Derives PBKDF2-HMAC-SHA256 for `pin` and compares in constant time against `expected_hex`.
/// All sensitive buffers are zeroized on drop and never leave Rust memory.
pub fn verify_pin_pbkdf2(pin: &[u8], salt: &[u8], iterations: u32, expected_hex: &str) -> bool {
    if iterations == 0 || expected_hex.len() != 64 {
        return false;
    }
    let expected = match hex::decode(expected_hex.trim()) {
        Ok(bytes) if bytes.len() == 32 => Zeroizing::new(bytes),
        _ => return false,
    };
    let derived = match pbkdf2_hmac_sha256(pin, salt, iterations, 32) {
        Ok(buf) => buf,
        Err(_) => return false,
    };
    bool::from(derived.ct_eq(&expected))
}

pub fn constant_time_eq(a: &[u8], b: &[u8]) -> bool {
    bool::from(a.ct_eq(b))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_sha256_empty() {
        assert_eq!(
            sha256_hex(b""),
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        );
    }

    #[test]
    fn test_hmac_sha256_rfc4231() {
        let key = [0x0bu8; 20];
        let data = b"Hi There";
        let mac = hmac_sha256(&key, data).unwrap();
        assert_eq!(
            hex::encode(mac),
            "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7"
        );
    }

    #[test]
    fn test_pbkdf2_rfc6070_style_vector() {
        let dk = pbkdf2_hmac_sha256(b"password", b"salt", 1, 32).unwrap();
        assert_eq!(
            hex::encode(&*dk),
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b"
        );
        let dk2 = pbkdf2_hmac_sha256(b"password", b"salt", 2, 32).unwrap();
        assert_eq!(
            hex::encode(&*dk2),
            "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43"
        );
    }

    #[test]
    fn test_verify_pin_pbkdf2_constant_time() {
        let pin = b"123456";
        let salt = b"randomsalt123456";
        let derived = pbkdf2_hmac_sha256(pin, salt, 1000, 32).unwrap();
        let expected_hex = hex::encode(&*derived);
        assert!(verify_pin_pbkdf2(pin, salt, 1000, &expected_hex));
        assert!(!verify_pin_pbkdf2(b"654321", salt, 1000, &expected_hex));
        assert!(!verify_pin_pbkdf2(pin, salt, 1000, "not_hex"));
        assert!(!verify_pin_pbkdf2(pin, salt, 0, &expected_hex));
    }

    #[test]
    fn test_constant_time_eq() {
        assert!(constant_time_eq(b"abcdef", b"abcdef"));
        assert!(!constant_time_eq(b"abcdef", b"abcdeg"));
        assert!(!constant_time_eq(b"abc", b"abcd"));
    }
}
