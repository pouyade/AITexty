import re
import unicodedata

URL_RE = re.compile(r"(https?://\S+|www\.\S+)", re.IGNORECASE)
TOKEN_RE = re.compile(r"[\w]{2,}", re.UNICODE)

_DIGIT_TRANSLATION = str.maketrans({
    "۰": "0", "۱": "1", "۲": "2", "۳": "3", "۴": "4",
    "۵": "5", "۶": "6", "۷": "7", "۸": "8", "۹": "9",
    "٠": "0", "١": "1", "٢": "2", "٣": "3", "٤": "4",
    "٥": "5", "٦": "6", "٧": "7", "٨": "8", "٩": "9",
})

def normalize_text(text: str) -> str:
    text = str(text).lower()
    text = text.replace("ي", "ی").replace("ى", "ی").replace("ك", "ک")
    text = text.translate(_DIGIT_TRANSLATION)
    text = URL_RE.sub(" urltoken ", text)
    text = re.sub(r"\d+", " numbertoken ", text)
    text = text.replace("\u0640", "")  # Arabic tatweel
    text = "".join(
        ch for ch in text
        if unicodedata.category(ch) != "Mn"
    )
    text = text.replace("\u200c", " ")  # ZWNJ
    return text

def tokenize(text: str):
    return TOKEN_RE.findall(normalize_text(text))
