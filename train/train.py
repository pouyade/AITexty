from pathlib import Path
import joblib
import pandas as pd

from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.model_selection import train_test_split
from sklearn.naive_bayes import MultinomialNB
from sklearn.pipeline import Pipeline
from sklearn.metrics import classification_report

from text_utils import normalize_text, tokenize

ROOT = Path(__file__).resolve().parent
DATA_DIR = ROOT / "datasets"
MODEL_DIR = ROOT.parent / "model"
MODEL_DIR.mkdir(parents=True, exist_ok=True)

def load_data():
    frames = []
    for filename in ("english.csv", "persian.csv"):
        path = DATA_DIR / filename
        if path.exists():
            df = pd.read_csv(path)
            if not {"label", "message"}.issubset(df.columns):
                raise ValueError(f"{path} must contain label,message columns")
            frames.append(df[["label", "message"]])
    if not frames:
        raise FileNotFoundError("No CSV datasets found in training/datasets")
    data = pd.concat(frames, ignore_index=True).dropna()
    data["label"] = data["label"].str.strip().str.lower()
    data["message"] = data["message"].astype(str)
    data = data[data["label"].isin(["ham", "spam"])]
    if data["label"].nunique() != 2:
        raise ValueError("Dataset must contain both ham and spam labels")
    return data

data = load_data()
X_train, X_test, y_train, y_test = train_test_split(
    data["message"],
    data["label"],
    test_size=0.20,
    random_state=42,
    stratify=data["label"],
)

model = Pipeline([
    ("tfidf", TfidfVectorizer(
        preprocessor=normalize_text,
        tokenizer=tokenize,
        token_pattern=None,
        lowercase=False,
        ngram_range=(1, 2),
        max_features=20000,
        sublinear_tf=True,
    )),
    ("classifier", MultinomialNB(alpha=0.3)),
])

model.fit(X_train, y_train)
joblib.dump(model, MODEL_DIR / "sms_spam_pipeline.joblib")

test = pd.DataFrame({"label": y_test, "message": X_test})
test.to_csv(MODEL_DIR / "test.csv", index=False)

print(f"Training messages: {len(X_train)}")
print(f"Test messages: {len(X_test)}")
print(classification_report(y_test, model.predict(X_test), digits=4))
print(f"Saved model to: {MODEL_DIR / 'sms_spam_pipeline.joblib'}")
