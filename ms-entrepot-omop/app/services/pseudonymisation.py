import hashlib
import hmac
from datetime import date

from app.config import get_ins_system, get_pseudonym_key


def pseudonymiser(ins: str) -> str:
    """Génère un pseudonyme déterministe HMAC-SHA256 à partir de l'INS."""
    cle = get_pseudonym_key()
    h = hmac.new(cle.encode("utf-8"), ins.encode("utf-8"), hashlib.sha256).hexdigest()
    return f"P-{h[:8].upper()}"


def anonymiser_patient(patient: dict, aujourd_hui: date | None = None) -> dict:
    """Anonymise la ressource Patient en retournant uniquement le pseudonyme, le sexe OMOP et la tranche d'âge."""
    ins_system = get_ins_system()
    ins = None
    for ident in patient.get("identifier", []):
        if ident.get("system") == ins_system:
            ins = ident.get("value")
            break
    if not ins:
        raise ValueError(f"Identifiant INS ({ins_system}) absent ou invalide.")

    gender = patient.get("gender")
    if gender == "male":
        sexe = 8507
    elif gender == "female":
        sexe = 8532
    else:
        raise ValueError(f"Sexe absent ou non reconnu : {gender}")

    birth_str = patient.get("birthDate")
    if not birth_str:
        raise ValueError("birthDate absent de la ressource Patient.")
    birth_date = date.fromisoformat(birth_str)
    ref_date = aujourd_hui if aujourd_hui is not None else date.today()

    age = ref_date.year - birth_date.year - ((ref_date.month, ref_date.day) < (birth_date.month, birth_date.day))
    if age < 0:
        raise ValueError(f"Date de naissance postérieure à la date de référence : {birth_str}")

    if age >= 85:
        tranche_age = "85+"
    else:
        lower = (age // 5) * 5
        tranche_age = f"{lower}-{lower + 4}"

    return {
        "pseudonyme": pseudonymiser(ins),
        "sexe": sexe,
        "tranche_age": tranche_age,
    }
