from pathlib import Path
import joblib
import pandas as pd
from sklearn.metrics import (
    classification_report, confusion_matrix,
    precision_score, recall_score, f1_score
)

ROOT = Path(__file__).resolve().parent
MODEL_DIR = ROOT.parent / "model"
model_path = MODEL_DIR / "sms_spam_pipeline.joblib"
test_path = MODEL_DIR / "test.csv"

if not model_path.exists() or not test_path.exists():
    raise FileNotFoundError("Run python training/train.py first")

model = joblib.load(model_path)
test = pd.read_csv(test_path).dropna(subset=["label", "message"])
y_true = test["label"].astype(str)
y_pred = model.predict(test["message"].astype(str))

print("Classification report:")
print(classification_report(y_true, y_pred, labels=["ham", "spam"], digits=4))
print("Confusion matrix (rows=true, columns=predicted; ham, spam):")
print(confusion_matrix(y_true, y_pred, labels=["ham", "spam"]))
print(f"Spam precision: {precision_score(y_true, y_pred, pos_label='spam', zero_division=0):.4f}")
print(f"Spam recall:    {recall_score(y_true, y_pred, pos_label='spam', zero_division=0):.4f}")
print(f"Spam F1:        {f1_score(y_true, y_pred, pos_label='spam', zero_division=0):.4f}")

# Show examples the model got wrong for manual inspection.
wrong = test.loc[y_true != y_pred].copy()
wrong["predicted"] = y_pred[y_true != y_pred]
wrong.to_csv(MODEL_DIR / "misclassified.csv", index=False)
print(f"Misclassified examples saved to {MODEL_DIR / 'misclassified.csv'}")
