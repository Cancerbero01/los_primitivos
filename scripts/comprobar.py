"""Genera resultados.json comparando nuestras apuestas con los sorteos.

Entradas (en la raíz del repositorio):
  datos.json    -> config, boletos y jugadores (lo edita el administrador)
  (movimientos.json, con las aportaciones y gastos del fondo, solo lo usa la app)
  sorteos.json  -> combinación ganadora de cada sorteo (la añade el administrador
                   o, en el futuro, una fuente automática)
Salida:
  resultados.json -> un registro por sorteo jugado (jueves y sábados)

Uso: python scripts/comprobar.py [--hasta AAAA-MM-DD]
"""
import argparse
import json
from datetime import date, timedelta
from itertools import combinations
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
DIAS_DE_SORTEO = {3, 5}  # jueves=3, sábado=5 (lunes=0)
PREMIO_FIJO_5A = 8.00    # 3 aciertos: premio fijo de La Primitiva


def leer(nombre, defecto=None):
    ruta = RAIZ / nombre
    if not ruta.exists():
        return defecto
    return json.loads(ruta.read_text(encoding="utf-8"))


def fechas_de_sorteo(desde: date, hasta: date):
    d = desde
    while d <= hasta:
        if d.weekday() in DIAS_DE_SORTEO:
            yield d
        d += timedelta(days=1)


def boleto_vigente(boletos, fecha: date):
    vigentes = [b for b in boletos if date.fromisoformat(b["desde"]) <= fecha]
    return max(vigentes, key=lambda b: b["desde"]) if vigentes else None


def apuestas_de(boleto):
    """Cada apuesta como combinación de 6. Una múltiple se desarrolla en C(n, 6)."""
    if boleto["tipo"] == "multiple":
        return [list(c) for linea in boleto["apuestas"] for c in combinations(sorted(linea), 6)]
    return [sorted(a) for a in boleto["apuestas"]]


def categoria(aciertos, complementario_ok):
    if aciertos == 6:
        return "1"
    if aciertos == 5 and complementario_ok:
        return "2"
    return {5: "3", 4: "4", 3: "5"}.get(aciertos)


def comprobar(fecha: date, boleto, precio, sorteo):
    apuestas = apuestas_de(boleto)
    registro = {
        "fecha": fecha.isoformat(),
        "num_apuestas": len(apuestas),
        "coste": round(len(apuestas) * precio, 2),
    }
    if sorteo is None:
        registro["estado"] = "pendiente_resultado"
        return registro

    ganadora = set(sorteo["combinacion"])
    comp = sorteo["complementario"]
    premios_cat = {str(k): v for k, v in (sorteo.get("premios") or {}).items()}
    premios_cat.setdefault("5", PREMIO_FIJO_5A)

    detalle, total, falta_importe = [], 0.0, False
    for a in apuestas:
        acierto = len(ganadora.intersection(a))
        cat = categoria(acierto, comp in a)
        premio = None
        if cat:
            premio = premios_cat.get(cat)
            if premio is None:
                falta_importe = True
            else:
                total += premio
        detalle.append({"apuesta": a, "aciertos": acierto,
                        "complementario": comp in a, "categoria": cat, "premio": premio})

    reintegro_ok = sorteo["reintegro"] == boleto.get("reintegro")
    reintegro = round(len(apuestas) * precio, 2) if reintegro_ok else 0.0
    total += reintegro

    registro.update({
        "combinacion": sorted(ganadora),
        "complementario": comp,
        "reintegro": sorteo["reintegro"],
        "reintegro_acertado": reintegro_ok,
        "importe_reintegro": reintegro,
        "apuestas": detalle,
        "premio_total": round(total, 2),
        "estado": "pendiente_importes" if falta_importe else "completo",
    })
    return registro


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--hasta", default=date.today().isoformat())
    args = p.parse_args()

    datos = leer("datos.json")
    sorteos = {s["fecha"]: s for s in leer("sorteos.json", {"sorteos": []})["sorteos"]}
    cfg = datos["config"]
    inicio, hasta = date.fromisoformat(cfg["inicio"]), date.fromisoformat(args.hasta)

    registros = []
    for f in fechas_de_sorteo(inicio, hasta):
        boleto = boleto_vigente(datos["boletos"], f)
        if boleto:
            registros.append(comprobar(f, boleto, cfg["precio_apuesta"], sorteos.get(f.isoformat())))

    salida = {"generado": date.today().isoformat(), "sorteos": registros}
    (RAIZ / "resultados.json").write_text(
        json.dumps(salida, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    pendientes = sum(r["estado"] != "completo" for r in registros)
    premios = sum(r.get("premio_total", 0) for r in registros)
    print(f"{len(registros)} sorteos, {pendientes} pendientes, premios {premios:.2f} EUR")


if __name__ == "__main__":
    main()
