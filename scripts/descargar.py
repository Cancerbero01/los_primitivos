"""Rellena en sorteos.json los resultados que faltan, a partir del histórico
público de lotoideas.com (hoja de Google publicada en CSV; gratis y sin clave).

- Solo trae la combinación, el complementario y el reintegro: NO trae importes
  de premios. Si nos toca algo de 1ª a 4ª, el importe hay que meterlo a mano
  (la 5ª son 8 EUR fijos).
- Los resultados metidos a mano en sorteos.json nunca se sobrescriben.
- lotoideas actualiza a mano y puede tardar algún día; por eso el workflow se
  ejecuta a diario y --verificar deja un margen de DIAS_MARGEN días.

Uso:
  python scripts/descargar.py              # descarga lo que falte
  python scripts/descargar.py --verificar  # falla si falta algún sorteo antiguo
"""
import argparse
import csv
import io
import json
import sys
import urllib.request
from datetime import date, datetime, timedelta
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from comprobar import RAIZ, boleto_vigente, fechas_de_sorteo, leer  # noqa: E402

# Pestaña "2013 en adelante" del histórico de lotoideas.com
CSV = ("https://docs.google.com/spreadsheets/d/e/2PACX-1vTov1BuA0nkVGTS48arpPFkc9cG7B40Xi3BfY6iqcWTrMwCBg5b50"
       "-WwvnvaR6mxvFHbDBtYFKg5IsJ/pub?gid=1&single=true&output=csv")
DIAS_MARGEN = 3


def descargar_historico():
    """Devuelve {fecha_iso: sorteo} con lo que publica lotoideas."""
    req = urllib.request.Request(CSV, headers={"User-Agent": "los-primitivos/1.0 (GitHub Actions)"})
    with urllib.request.urlopen(req, timeout=60) as r:
        texto = r.read().decode("utf-8-sig")
    sorteos = {}
    for fila in csv.reader(io.StringIO(texto)):
        # FECHA, N1..N6, COMP., R., JOKER
        try:
            f = datetime.strptime(fila[0].strip(), "%d/%m/%Y").date()
            nums = [int(x) for x in fila[1:7]]
            comp, reint = int(fila[7]), int(fila[8])
        except (ValueError, IndexError):
            continue  # cabecera o fila incompleta
        if len(set(nums)) != 6 or not all(1 <= n <= 49 for n in nums) or not 0 <= reint <= 9:
            print(f"::warning::Fila rara en lotoideas, ignorada: {fila}")
            continue
        sorteos[f.isoformat()] = {
            "fecha": f.isoformat(),
            "combinacion": sorted(nums),
            "complementario": comp,
            "reintegro": reint,
            "fuente": "lotoideas",
        }
    if not sorteos:
        raise SystemExit("::error::El CSV de lotoideas no trae ningún sorteo: ¿ha cambiado de formato?")
    return sorteos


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

    datos = leer("datos.json")
    arch = leer("sorteos.json", {"sorteos": []})
    por_fecha = {s["fecha"]: s for s in arch["sorteos"]}
    inicio = date.fromisoformat(datos["config"]["inicio"])
    hoy = date.today()

    if args.verificar:
        faltan = [f.isoformat() for f in fechas_de_sorteo(inicio, hoy - timedelta(days=DIAS_MARGEN))
                  if boleto_vigente(datos["boletos"], f) and f.isoformat() not in por_fecha]
        if faltan:
            print(f"::error::Faltan resultados de: {', '.join(faltan)}. Mételos a mano en sorteos.json.")
            sys.exit(1)
        print("Todos los sorteos anteriores tienen resultado.")
        return

    pendientes = [f for f in fechas_de_sorteo(inicio, hoy)
                  if boleto_vigente(datos["boletos"], f) and f.isoformat() not in por_fecha]
    if not pendientes:
        print("No falta ningún sorteo.")
        return

    historico = descargar_historico()
    for f in pendientes:
        nuevo = historico.get(f.isoformat())
        if nuevo:
            por_fecha[f.isoformat()] = nuevo
            print(f"{f}: resultado descargado")
        else:
            print(f"{f}: todavía no está en lotoideas")

    guardar(arch, por_fecha)


if __name__ == "__main__":
    main()
