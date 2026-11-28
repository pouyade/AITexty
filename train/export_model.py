from pathlib import Path
import json
import joblib
import numpy as np

ROOT = Path(__file__).resolve().parent
MODEL_DIR = ROOT.parent / "model"
model = joblib.load(MODEL_DIR / "sms_spam_pipeline.joblib")

vectorizer = model.named_steps["tfidf"]
classifier = model.named_steps["classifier"]

# sklearn vocabulary maps token -> feature index. Kotlin uses the same indices.
vocabulary = vectorizer.vocabulary_
vocab_by_index = [""] * len(vocabulary)
for token, index in vocabulary.items():
    vocab_by_index[index] = token

payload = {
    "formatVersion": 1,
    "labels": [str(x) for x in classifier.classes_],
    "vocabulary": vocab_by_index,
    "idf": [float(x) for x in vectorizer.idf_],
    "featureLogProb": classifier.feature_log_prob_.astype(float).tolist(),
    "classLogPrior": classifier.class_log_prior_.astype(float).tolist(),
    "spamThreshold": 0.90,
    "normalization": "sms-normalizer-v1",
}

output = MODEL_DIR / "classifier.json"
with output.open("w", encoding="utf-8") as f:
    json.dump(payload, f, ensure_ascii=False, separators=(",", ":"))

print(f"Exported {len(vocab_by_index)} features to {output}")
print("Copy classifier.json into Android app/src/main/assets/")
