from fastapi import FastAPI
from pydantic import BaseModel, Field
from typing import List, Optional
from app.ml.fraud_scorer import FraudScoringEngine

app = FastAPI(title="ms-ia-fraude (Groupe G1)", version="1.0.0")
engine = FraudScoringEngine()


class FraudAnalyzeRequest(BaseModel):
    fse_id: str
    ins: str
    inpe_praticien: str
    date_soin: str
    montant_total_facture: float
    base_tnr: float
    actes_ngap: List[str] = Field(default_factory=list)
    # Optional contextual features enriched by G1/G4 history
    acts_last_30d: Optional[int] = 1
    doctor_daily_volume: Optional[int] = 15
    provider_pair_density: Optional[float] = 0.12


@app.get("/health")
def health():
    return {"status": "UP", "service": "ms-ia-fraude", "port": 8003}


@app.post("/api/v1/fraud/analyze")
def analyze_fraud(payload: FraudAnalyzeRequest):
    return engine.analyze(
        fse_id=payload.fse_id,
        montant_total_facture=payload.montant_total_facture,
        base_tnr=payload.base_tnr,
        actes_ngap=payload.actes_ngap,
        acts_last_30d=payload.acts_last_30d or 1,
        doctor_daily_volume=payload.doctor_daily_volume or 15,
        provider_pair_density=payload.provider_pair_density or 0.12
    )