"""Check the training column order, category encoding and class mapping."""

import csv
from pathlib import Path

import numpy as np
import pandas as pd
import pytest

from app.inference import FEATURE_COLUMNS, INPUT_FIELDS, predict_outcome, validate_model
from app.schemas import PredictionRequest


class Classifier:
    classes_ = np.array([0, 1])
    n_features_in_ = 13
    feature_names_in_ = np.array(FEATURE_COLUMNS)

    def __init__(self, label: int) -> None:
        self.label = label

    def predict(self, row: pd.DataFrame) -> np.ndarray:
        assert list(row.columns) == FEATURE_COLUMNS
        np.testing.assert_allclose(
            row.to_numpy(), [[80, 1.020, 0, 0, 1, 36, 1.1, 138, 4.2, 14.6, 7800, 5.1, 0]]
        )
        return np.array([self.label])


@pytest.mark.parametrize(("label", "outcome"), [(0, "NORMAL"), (1, "CKD_RISK")])
def test_maps_estimator_label(label, outcome, valid_payload):
    assert predict_outcome(PredictionRequest(**valid_payload), Classifier(label)) == outcome


def test_model_feature_order_matches_training_header():
    path = Path(__file__).resolve().parents[1] / "training" / "data" / "new_model.csv"
    with path.open() as file:
        assert next(csv.reader(file)) == [*FEATURE_COLUMNS, "Class"]
    assert list(PredictionRequest.model_fields) == INPUT_FIELDS
    assert all(field.is_required() for field in PredictionRequest.model_fields.values())


def test_rejects_another_feature_count():
    model = Classifier(0)
    model.n_features_in_ = 24
    with pytest.raises(ValueError, match="Model must have 13 features"):
        validate_model(model)


def test_rejects_wrong_feature_order():
    model = Classifier(0)
    model.feature_names_in_ = model.feature_names_in_[::-1]
    with pytest.raises(ValueError, match="Model feature names"):
        validate_model(model)


def test_rejects_wrong_classes():
    model = Classifier(0)
    model.classes_ = np.array([1, 0])
    with pytest.raises(ValueError, match="Model classes must be"):
        validate_model(model)


def test_bundled_pipeline_reproduces_its_held_out_metrics():
    """Exercise the actual artifact, independently of FakeModel API fixtures."""
    import hashlib
    import json
    from sklearn.metrics import confusion_matrix, f1_score, roc_auc_score
    from imblearn.pipeline import Pipeline
    from app.inference import load_model

    root = Path(__file__).resolve().parents[1]
    artifact = root / 'app/models/best_model.pkl'
    metadata = json.loads(artifact.with_suffix('.metrics.json').read_text())
    assert hashlib.sha256(artifact.read_bytes()).hexdigest() == metadata['artifactSha256']
    data_path = root / 'training/data/new_model.csv'
    assert hashlib.sha256(data_path.read_bytes()).hexdigest() == metadata['dataset']['sha256']
    model = load_model(str(artifact))
    assert isinstance(model, Pipeline)
    assert list(model.named_steps) == ['imputer', 'smote', 'classifier']
    data = pd.read_csv(data_path)
    held_out = data.iloc[metadata['split']['testIndices']]
    features = held_out[FEATURE_COLUMNS].values
    actual = held_out['Class'].values
    predicted = model.predict(features)
    probability = model.predict_proba(features)[:, 1]
    assert confusion_matrix(actual, predicted).tolist() == metadata['metrics']['confusion_matrix']
    assert f1_score(actual, predicted, average='macro') == pytest.approx(metadata['metrics']['f1_macro'])
    assert roc_auc_score(actual, probability) == pytest.approx(metadata['metrics']['roc_auc'])
