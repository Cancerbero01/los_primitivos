"""Descarga de loteriasapi.com los resultados que faltan en sorteos.json.

- Necesita la variable de entorno API_LOTERIAS (secreto de GitHub). Sin ella no hace nada.
- Plan gratuito: 50 peticiones EN TOTAL. Por eso pide como mucho MAX_PETICIONES
  por ejecución y solo los sorteos que faltan (o a los que les falta el importe
  de un premio que nos ha tocado).
- Los resultados metidos a mano en sorteos.json nunca se sobrescriben.

Uso:
  python scripts/descargar.py              # descarga lo que falte
  python scripts/descargar.py --verificar  # falla si falta algún sorteo de días anteriores
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
from datetime import date, timedelta
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from comprobar import RAIZ, apuestas_de, boleto_vigente, categoria, fechas_de_sorteo, leer  # noqa: E402

API = "https://api.loteriasapi.com/api/v1/results/primitiva/date/{}"
MAX_PETICIONES = 2


def importe(texto):
    """'125.000,00 €' -> 125000.0"""
    limpio = re.sub(r"[^\d,]", "", texto or "").replace(",", ".")
    return float(limpio) if limpio else None


def categoria_de(nombre):
    """Traduce el nombre de categoría de la API a nuestras categorías 1..5."""
    n = re.sub(r"\d+\s*ª", "", (nombre or "").lower())  # quita el ordinal "2ª"
    if "especial" in n or "reintegro" in n:
        return None
    m = re.search(r"(\d)", n)
    if not m:
        return None
    aciertos = int(m.group(1))
    if aciertos == 5:
        return "2" if re.search(r"\+\s*c|compl", n) else "3"
    return {6: "1", 4: "4", 3: "5"}.get(aciertos)


def pedir(fecha, clave):
    req = urllib.request.Request(
        API.format(fecha.isoformat()),
        headers={"X-API-Key": clave, "Accept": "application/json",
                 "User-Agent": "los-primitivos/1.0 (GitHub Actions)"},
    )
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            cuerpo = json.load(r)
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return None
        if e.code == 402:
            print("::warning::Se han agotado las peticiones gratuitas de loteriasapi.com")
            return None
        raise
    d = cuerpo.get("data")
    if isinstance(d, list):
        d = d[0] if d else None
    if not d or not d.get("combination") or d.get("status") not in (None, "COMPLETED"):
        return None

    extra = d.get("resultData") or {}
    sorteo = {
        "fecha": fecha.isoformat(),
        "combinacion": sorted(int(x) for x in d["combination"]),
        "complementario": int(extra["complementario"]),
        "reintegro": int(extra["reintegro"]),
        "fuente": "loteriasapi",
    }
    premios = {}
    for p in d.get("prizes") or []:
        cat = categoria_de(p.get("categoryName"))
        valor = importe(p.get("formattedPrize"))
        if cat and cat != "5" and valor:
            premios[cat] = valor
    if premios:
        sorteo["premios"] = premios
    return sorteo


def necesita_importes(sorteo, boleto):
    """True si nos ha tocado algo de 1ª a 4ª y no tenemos el importe."""
    ganadora = set(sorteo["combinacion"])
    premios = sorteo.get("premios") or {}
    for a in apuestas_de(boleto):
        cat = categoria(len(ganadora.intersection(a)), sorteo["complementario"] in a)
        if cat and cat != "5" and cat not in premios:
            return True
    return False


def guardar(arch, por_fecha):
    lineas = [json.dumps(s, ensure_ascii=False, separators=(", ", ": "))
              for _, s in sorted(por_fecha.items())]
    cuerpo = ",\n    ".join(lineas)
    ayuda = json.dumps(arch.get("_ayuda", ""), ensure_ascii=False)
    texto = '{\n  "_ayuda": %s,\n  "sorteos": [\n    %s\n  ]\n}\n' % (ayuda, cuerpo) if lineas \
        else '{\n  "_ayuda": %s,\n  "sorteos": []\n}\n' % ayuda
    (RAIZ / "sorteos.json").write_text(texto, encoding="utf-8")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--verificar", action="store_true")
    args = p.parse_args()

    clave = os.environ.get("API_LOTERIAS", "").strip()
    datos = leer("datos.json")
    arch = leer("sorteos.json", {"sorteos": []})
    por_fecha = {s["fecha"]: s for s in arch["sorteos"]}
    inicio = date.fromisoformat(datos["config"]["inicio"])
    hoy = date.today()

    if args.verificar:
        faltan = [f.isoformat() for f in fechas_de_sorteo(inicio, hoy - timedelta(days=1))
                  if boleto_vigente(datos["boletos"], f) and f.isoformat() not in por_fecha]
        if faltan:
            print(f"::error::Faltan resultados de: {', '.join(faltan)}. Mételos a mano en sorteos.json.")
            sys.exit(1)
        print("Todos los sorteos anteriores tienen resultado.")
        return

    if not clave:
        print("::warning::No hay secreto API_LOTERIAS: no se descarga nada.")
        return

    peticiones = 0
    for f in fechas_de_sorteo(inicio, hoy):
        boleto = boleto_vigente(datos["boletos"], f)
        if not boleto:
            continue
        actual = por_fecha.get(f.isoformat())
        if actual and not necesita_importes(actual, boleto):
            continue
        if peticiones >= MAX_PETICIONES:
            print("Límite de peticiones por ejecución alcanzado; el resto, en la próxima.")
            break
        peticiones += 1
        nuevo = pedir(f, clave)
        if not nuevo:
            print(f"{f}: todavía sin resultado en la API")
        elif actual is None:
            por_fecha[f.isoformat()] = nuevo
            print(f"{f}: resultado descargado")
        elif nuevo.get("premios"):
            actual["premios"] = {**nuevo["premios"], **(actual.get("premios") or {})}
            print(f"{f}: importes de premios descargados")

    guardar(arch, por_fecha)
    print(f"Peticiones usadas en esta ejecución: {peticiones}")


if __name__ == "__main__":
    main()
