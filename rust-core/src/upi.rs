//! Strict UPI payment URI builder & amount validator for ZEVU Buy Me a Coffee.
//! Never fabricates payment success, never collects sensitive credentials.

pub const DEFAULT_UPI_ID: &str = "9389091301@fam";
pub const DEFAULT_PAYEE_NAME: &str = "Krishna";
pub const DEFAULT_NOTE: &str = "Support ZEVU";
pub const MAX_AMOUNT_INR: f64 = 100_000.0;

#[derive(Debug, PartialEq)]
pub enum UpiError {
    Empty,
    Malformed,
    NonPositive,
    TooLarge,
    TooManyDecimals,
}

impl UpiError {
    pub fn message(&self) -> &'static str {
        match self {
            UpiError::Empty => "Enter an amount in INR",
            UpiError::Malformed => "Enter a valid number (e.g. 50 or 75.50)",
            UpiError::NonPositive => "Amount must be greater than ₹0",
            UpiError::TooLarge => "Amount cannot exceed ₹1,00,000",
            UpiError::TooManyDecimals => "Use at most 2 decimal places",
        }
    }
}

/// Validates and normalizes an Indian Rupee amount string.
pub fn validate_amount(raw: &str) -> Result<String, UpiError> {
    let trimmed = raw.trim().replace(',', "").replace('₹', "");
    if trimmed.is_empty() {
        return Err(UpiError::Empty);
    }
    if trimmed.starts_with('-') || trimmed.starts_with('+') {
        return Err(UpiError::NonPositive);
    }
    let mut dot_count = 0usize;
    let mut decimals = 0usize;
    let mut saw_dot = false;
    for ch in trimmed.chars() {
        if ch == '.' {
            dot_count += 1;
            saw_dot = true;
            if dot_count > 1 {
                return Err(UpiError::Malformed);
            }
        } else if ch.is_ascii_digit() {
            if saw_dot {
                decimals += 1;
            }
        } else {
            return Err(UpiError::Malformed);
        }
    }
    if decimals > 2 {
        return Err(UpiError::TooManyDecimals);
    }
    let value: f64 = trimmed.parse().map_err(|_| UpiError::Malformed)?;
    if !value.is_finite() || value <= 0.0 {
        return Err(UpiError::NonPositive);
    }
    if value > MAX_AMOUNT_INR {
        return Err(UpiError::TooLarge);
    }

    // Format cleanly: integers without ".00", fractional values with 2 decimals
    if (value.fract()).abs() < 1e-9 {
        Ok(format!("{:.0}", value))
    } else {
        Ok(format!("{:.2}", value))
    }
}

/// RFC 3986 percent-encoding (spaces encoded as %20 for universal UPI app compatibility).
pub fn percent_encode(input: &str) -> String {
    let mut out = String::with_capacity(input.len() + 8);
    for b in input.bytes() {
        match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(b as char);
            }
            _ => {
                out.push('%');
                out.push_str(&format!("{:02X}", b));
            }
        }
    }
    out
}

/// Builds a strictly encoded UPI payment URI.
pub fn build_upi_uri(
    upi_id: &str,
    payee_name: &str,
    raw_amount: &str,
    note: &str,
) -> Result<String, UpiError> {
    let amount = validate_amount(raw_amount)?;
    let pa_raw = if upi_id.trim().is_empty() { DEFAULT_UPI_ID } else { upi_id.trim() };
    let pn_raw = if payee_name.trim().is_empty() { DEFAULT_PAYEE_NAME } else { payee_name.trim() };
    let tn_raw = if note.trim().is_empty() { DEFAULT_NOTE } else { note.trim() };

    // UPI spec permits literal '@' inside pa; encode all other reserved chars properly.
    let pa = pa_raw
        .split('@')
        .map(percent_encode)
        .collect::<Vec<_>>()
        .join("@");
    let pn = percent_encode(pn_raw);
    let tn = percent_encode(tn_raw);

    Ok(format!(
        "upi://pay?pa={}&pn={}&am={}&cu=INR&tn={}",
        pa, pn, amount, tn
    ))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_exact_expected_uri() {
        let uri = build_upi_uri(DEFAULT_UPI_ID, DEFAULT_PAYEE_NAME, "50", DEFAULT_NOTE).unwrap();
        assert_eq!(
            uri,
            "upi://pay?pa=9389091301@fam&pn=Krishna&am=50&cu=INR&tn=Support%20ZEVU"
        );
    }

    #[test]
    fn rejects_invalid_amounts() {
        assert_eq!(validate_amount("0"), Err(UpiError::NonPositive));
        assert_eq!(validate_amount("-10"), Err(UpiError::NonPositive));
        assert_eq!(validate_amount(""), Err(UpiError::Empty));
        assert_eq!(validate_amount("abc"), Err(UpiError::Malformed));
        assert_eq!(validate_amount("12.345"), Err(UpiError::TooManyDecimals));
        assert_eq!(validate_amount("200000"), Err(UpiError::TooLarge));
        assert_eq!(validate_amount("75.5"), Ok("75.50".to_string()));
        assert_eq!(validate_amount("₹100"), Ok("100".to_string()));
    }
}
