
#!/usr/bin/env python3

import argparse
import csv
import os
import re
import shutil
import tempfile
import unicodedata
from pathlib import Path

# Names and spelling variations to mask
SENSITIVE_NAMES = [
    "پویا",
    "دمکری",
    "دیزجی",
    "pouya",
    "demokri",
    "dizji",
]

MASK = "[MASKED]"

# Convert Persian and Arabic digits to ASCII for matching
DIGIT_TRANSLATION = str.maketrans(
    "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩",
    "01234567890123456789"
)


def normalize_digits(value: str) -> str:
    return value.translate(DIGIT_TRANSLATION)


def normalize_text(value: str) -> str:
    value = normalize_digits(value)
    return unicodedata.normalize("NFKC", value).casefold()


def mask_names(text: str) -> str:
    for name in SENSITIVE_NAMES:
        # Match names regardless of English capitalization
        pattern = re.compile(re.escape(name), re.IGNORECASE)
        text = pattern.sub(MASK, text)

    return text


def mask_phone_numbers(text: str, exact_numbers: list[str]) -> str:
    # Mask explicitly supplied phone numbers, allowing separators
    for number in exact_numbers:
        digits = re.sub(r"\D", "", normalize_digits(number))

        if not digits:
            continue

        # Permit spaces, hyphens, parentheses and dots between digits
        pattern = r"(?<!\d)" + r"[\s().+\-]*".join(
            re.escape(digit) for digit in digits
        ) + r"(?!\d)"

        text = re.sub(pattern, MASK, text)

    # Mask general phone-like numbers (8 to 15 digits)
    phone_pattern = re.compile(
        r"(?<!\w)(?:\+?\d[\d\s().\-]{6,}\d)(?!\w)"
    )

    def replace_phone(match):
        digits = re.sub(r"\D", "", normalize_digits(match.group()))

        if 8 <= len(digits) <= 15:
            return MASK

        return match.group()

    text = phone_pattern.sub(replace_phone, text)

    return text


def mask_text(value: str, exact_numbers: list[str]) -> str:
    if not value:
        return value

    value = mask_names(value)
    value = mask_phone_numbers(value, exact_numbers)

    return value


def process_csv(path: Path, exact_numbers: list[str]):
    if not path.exists():
        raise FileNotFoundError(f"File not found: {path}")

    backup = path.with_suffix(path.suffix + ".backup")

    # Preserve the original file only once
    if not backup.exists():
        shutil.copy2(path, backup)
        print(f"Backup created: {backup}")
    else:
        print(f"Existing backup preserved: {backup}")

    fd, temp_name = tempfile.mkstemp(
        suffix=".csv",
        dir=path.parent
    )
    os.close(fd)

    rows_processed = 0
    replacements = 0

    try:
        with path.open("r", encoding="utf-8-sig", newline="") as source:
            reader = csv.DictReader(source)

            if not reader.fieldnames:
                raise ValueError("CSV has no header row")

            with open(temp_name, "w", encoding="utf-8-sig", newline="") as output:
                writer = csv.DictWriter(
                    output,
                    fieldnames=reader.fieldnames
                )
                writer.writeheader()

                for row in reader:
                    rows_processed += 1

                    for column, value in row.items():
                        if value is None:
                            continue

                        masked = mask_text(value, exact_numbers)

                        if masked != value:
                            replacements += 1

                        row[column] = masked

                    writer.writerow(row)

        # Replace original only after successful processing
        shutil.move(temp_name, path)

        print("\nCompleted successfully.")
        print(f"Rows processed: {rows_processed}")
        print(f"Fields changed: {replacements}")
        print(f"Updated file: {path}")

    except Exception:
        if os.path.exists(temp_name):
            os.remove(temp_name)
        raise


def main():
    parser = argparse.ArgumentParser(
        description="Mask personal names and phone numbers in a CSV."
    )

    parser.add_argument(
        "file",
        nargs="?",
        default="dataset.csv",
        help="CSV file to update (default: dataset.csv)"
    )

    parser.add_argument(
        "--phone",
        action="append",
        default=[],
        help="Your exact phone number. Can be supplied more than once."
    )

    args = parser.parse_args()

    process_csv(Path(args.file), args.phone)


if __name__ == "__main__":
    main()
