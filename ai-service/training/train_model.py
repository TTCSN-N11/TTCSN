"""Reproduce the notebook's 13-feature Pipeline, CV search and held-out evaluation.

Run from ai-service: python training/train_model.py --trials 30 --jobs 2
The held-out 20% is never used for imputation, SMOTE or hyperparameter selection.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from datetime import datetime, timezone
from importlib.metadata import version
from pathlib import Path

import joblib
import numpy as np
import optuna
import pandas as pd
from imblearn.over_sampling import SMOTE
from imblearn.pipeline import Pipeline
from sklearn.ensemble import RandomForestClassifier
from sklearn.impute import SimpleImputer
from sklearn.metrics import accuracy_score, confusion_matrix, f1_score, precision_score, recall_score, roc_auc_score
from sklearn.model_selection import StratifiedKFold, cross_val_score, train_test_split

ROOT = Path(__file__).resolve().parents[1]
FEATURES = ['Bp', 'Sg', 'Al', 'Su', 'Rbc', 'Bu', 'Sc', 'Sod', 'Pot', 'Hemo', 'Wbcc', 'Rbcc', 'Htn']
SEED = 42


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--trials', type=int, default=30)
    parser.add_argument('--jobs', type=int, default=2)
    parser.add_argument('--output', type=Path, default=ROOT / 'app/models/best_model.pkl')
    args = parser.parse_args()
    if args.trials < 1 or args.jobs < 1:
        parser.error('trials and jobs must be positive')
    data_path = ROOT / 'training/data/new_model.csv'
    data = pd.read_csv(data_path)
    if list(data.columns) != [*FEATURES, 'Class']:
        raise ValueError('Unexpected training column order')
    X, y = data[FEATURES].values, data['Class'].values.astype(int)
    indices = np.arange(len(data))
    train, test = train_test_split(indices, test_size=0.2, random_state=SEED, stratify=y)
    cv = StratifiedKFold(n_splits=5, shuffle=True, random_state=SEED)

    def pipeline(params: dict) -> Pipeline:
        return Pipeline([
            ('imputer', SimpleImputer(strategy='median')),
            ('smote', SMOTE(random_state=SEED)),
            ('classifier', RandomForestClassifier(**params, random_state=SEED, n_jobs=args.jobs)),
        ])

    def objective(trial: optuna.Trial) -> float:
        params = {
            'n_estimators': trial.suggest_int('n_estimators', 100, 400, step=50),
            'max_depth': trial.suggest_int('max_depth', 3, 10),
            'min_samples_split': trial.suggest_int('min_samples_split', 2, 10),
            'min_samples_leaf': trial.suggest_int('min_samples_leaf', 1, 5),
            'max_features': trial.suggest_categorical('max_features', ['sqrt', 'log2', None]),
            'class_weight': trial.suggest_categorical('class_weight', ['balanced', 'balanced_subsample']),
        }
        return float(cross_val_score(pipeline(params), X[train], y[train], cv=cv, scoring='f1_macro', n_jobs=1).mean())

    optuna.logging.set_verbosity(optuna.logging.WARNING)
    study = optuna.create_study(direction='maximize', sampler=optuna.samplers.TPESampler(seed=SEED))
    study.optimize(objective, n_trials=args.trials)
    model = pipeline(study.best_params)
    model.fit(X[train], y[train])
    predicted = model.predict(X[test])
    probabilities = model.predict_proba(X[test])[:, list(model.classes_).index(1)]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(model, args.output)
    tn, fp, fn, tp = confusion_matrix(y[test], predicted, labels=[0, 1]).ravel()
    metrics = {
        'modelVersion': args.output.stem,
        'modelType': 'imblearn.pipeline.Pipeline',
        'pipelineSteps': ['imputer', 'smote', 'classifier'],
        'features': FEATURES,
        'encoding': {'Rbc': {'normal': 1, 'abnormal': 0}, 'Htn': {'yes': 1, 'no': 0}, 'Class': {'CKD_RISK': 1, 'NORMAL': 0}},
        'metrics': {
            'accuracy': accuracy_score(y[test], predicted),
            'precision': precision_score(y[test], predicted),
            'recall_ckd': recall_score(y[test], predicted),
            'specificity': float(tn / (tn + fp)),
            'f1_macro': f1_score(y[test], predicted, average='macro'),
            'roc_auc': roc_auc_score(y[test], probabilities),
            'confusion_matrix': [[int(tn), int(fp)], [int(fn), int(tp)]],
        },
        'crossValidation': {'folds': 5, 'f1_macro': study.best_value, 'trials': args.trials, 'bestParams': study.best_params},
        'dataset': {'totalRows': len(data), 'trainRows': len(train), 'testRows': len(test), 'sha256': hashlib.sha256(data_path.read_bytes()).hexdigest()},
        'split': {'seed': SEED, 'stratified': True, 'testIndices': test.tolist()},
        'artifactSha256': hashlib.sha256(args.output.read_bytes()).hexdigest(),
        'libraryVersions': {name: version(name) for name in ['scikit-learn', 'imbalanced-learn', 'numpy', 'pandas', 'joblib', 'optuna']},
        'trainedAt': datetime.now(timezone.utc).isoformat(),
    }
    args.output.with_suffix('.metrics.json').write_text(json.dumps(metrics, indent=2) + '\n')
    print(json.dumps({'model': str(args.output), 'metrics': metrics['metrics'], 'cvF1Macro': study.best_value}, indent=2))


if __name__ == '__main__':
    main()
