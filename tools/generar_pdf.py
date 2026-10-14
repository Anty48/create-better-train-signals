"""Genera docs/catalogo-senales.pdf a partir de docs/catalogo-senales.md (y sus fotos).

Uso: python tools/generar_pdf.py
Necesita: pip install markdown, y Google Chrome o Microsoft Edge instalados (se usan en modo headless).
"""
import pathlib
import re
import shutil
import subprocess
import sys

import markdown

RAIZ = pathlib.Path(__file__).resolve().parent.parent
DOCS = RAIZ / "docs"
ORIGEN = DOCS / "catalogo-senales.md"
HTML = DOCS / "catalogo-senales.html"
PDF = DOCS / "catalogo-senales.pdf"

NAVEGADORES = [
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
]

CSS = """
@page { size: A4; margin: 16mm 14mm 18mm 14mm; }
body { font-family: "Segoe UI", Arial, sans-serif; font-size: 10pt; line-height: 1.45; color: #1d1d1f; }
h1 { font-size: 20pt; margin: 0 0 4mm; }
h2 { font-size: 14pt; margin: 9mm 0 3mm; padding-bottom: 1.5mm; border-bottom: 1.5px solid #c9c9cf; break-after: avoid; }
h3 { font-size: 11.5pt; margin: 6mm 0 2mm; break-after: avoid; }
h2 + p, h3 + p { break-before: avoid; }
p, li { orphans: 3; widows: 3; }
ul > li::marker { content: "\\2022\\00a0\\00a0"; color: #55555c; }
a { color: #1a5fb4; text-decoration: none; word-break: break-word; }
code { font-family: Consolas, monospace; font-size: 9pt; background: #f1f1f4; padding: 0 3px; border-radius: 3px; }
table { border-collapse: collapse; width: 100%; font-size: 8.5pt; margin: 3mm 0; }
th, td { border: 1px solid #c9c9cf; padding: 1.6mm 2mm; text-align: left; vertical-align: top; }
th { background: #ececf1; }
tr { break-inside: avoid; }
p:has(> img) { display: inline-block; margin: 1mm 2mm 2mm 0; vertical-align: top; break-inside: avoid; }
img { max-height: 70mm; max-width: 85mm; border-radius: 2px; }
section.ficha { break-inside: avoid; }
"""


def agrupar_fichas(html):
    """Mete cada ficha (de un h3 al siguiente h3/h2) en un bloque que no se parte entre paginas,
    para que las fotos no queden separadas de su texto."""
    partes = re.split(r"(?=<h[23][ >])", html)
    salida = []
    for parte in partes:
        if parte.startswith("<h3"):
            fin = parte.find("<h2")  # por si la ultima ficha va pegada al siguiente apartado
            ficha, resto = (parte, "") if fin < 0 else (parte[:fin], parte[fin:])
            salida.append(f'<section class="ficha">{ficha}</section>{resto}')
        else:
            salida.append(parte)
    return "".join(salida)


def buscar_navegador():
    for ruta in NAVEGADORES:
        if pathlib.Path(ruta).exists():
            return ruta
    for nombre in ("chrome", "msedge", "chromium"):
        ruta = shutil.which(nombre)
        if ruta:
            return ruta
    sys.exit("No encuentro Chrome ni Edge para imprimir el PDF.")


def main():
    cuerpo = markdown.markdown(ORIGEN.read_text(encoding="utf-8"), extensions=["tables", "sane_lists"])
    cuerpo = agrupar_fichas(cuerpo)
    HTML.write_text(
        f'<!doctype html><html lang="es"><head><meta charset="utf-8">'
        f"<title>Catálogo de señales</title><style>{CSS}</style></head><body>{cuerpo}</body></html>",
        encoding="utf-8",
    )
    subprocess.run(
        [buscar_navegador(), "--headless=new", "--disable-gpu", "--no-pdf-header-footer",
         f"--print-to-pdf={PDF}", HTML.as_uri()],
        check=True, capture_output=True,
    )
    HTML.unlink()
    print(f"PDF generado: {PDF}")


if __name__ == "__main__":
    main()
