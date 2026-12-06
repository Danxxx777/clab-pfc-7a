"""Compruebo inventario documental contra OpenAPI; no pruebo servicios ni referencias remotas."""
from pathlib import Path
import re
import sys
import yaml

ROOT=Path(__file__).resolve().parents[1]
METHODS={"get","post","put","patch","delete","head","options"}

def comprobar(root=ROOT):
    spec=yaml.safe_load((root/"api/openapi.yaml").read_text(encoding="utf-8"))
    text=(root/"docs/desarrollo/contrato-e2.md").read_text(encoding="utf-8")
    expected={}
    for path,item in spec["paths"].items():
        for method,op in item.items():
            if method not in METHODS: continue
            rf=", ".join(r for r in op["x-requisitos"] if r.startswith("RF-")) or "Infraestructura"
            expected[(method.upper(),path)]=(op["operationId"],op["x-servicio"],op["x-estado"],rf)
    found={}
    pattern=r"^\| `(GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS) ([^`]+)` \| `([^`]+)` \| ([^|]+) \| ([^|]+) \| ([^|]+) \|$"
    for line in text.splitlines():
        match=re.match(pattern,line)
        if not match: continue
        method,path,identifier,service,state,rf=match.groups()
        key=(method,path)
        assert key not in found,f"Operación repetida: {key}"
        found[key]=(identifier,service.strip(),state.strip(),rf.strip())
    assert found==expected,"Inventario documental desactualizado respecto de OpenAPI"
    for i in range(1,17):
        rf=f"RF-{i:02d}"
        section=text.split(f"### {rf} /",1)[1].split("\n### ",1)[0].split("\nLa correspondencia",1)[0]
        ids=set(re.findall(r"`([^`]+)`",section))
        expected_ids={op["operationId"] for item in spec["paths"].values()
                      for method,op in item.items() if method in METHODS and rf in op["x-requisitos"]}
        assert ids==expected_ids,f"Índice de requisitos desactualizado: {rf}"
    bib="\n".join(p.read_text(encoding="utf-8") for p in (root/"docs").rglob("*.bib"))
    keys=set(re.findall(r"@\w+\s*\{\s*([^,\s]+)",bib))
    citations=set()
    for name in ("03_gateway.tex","04_api.tex","06_seguridad.tex","08_resiliencia.tex"):
        tex=(root/"docs/e2"/name).read_text(encoding="utf-8")
        for group in re.findall(r"\\(?:auto|text|par)?cite(?:\[[^\]]*\])*\{([^}]+)\}",tex):
            citations.update(k.strip() for k in group.split(","))
    assert citations<=keys,f"Faltan claves bibliográficas: {citations-keys}"
    api_tex=(root/"docs/e2/04_api.tex").read_text(encoding="utf-8")
    assert spec["info"]["version"] in api_tex,"Versión documental incorrecta"
    print(f"Correcto: {len(found)} operaciones, 16 índices RF/HU y {len(citations)} claves citadas.")
    print("Alcance: consistencia documental local; no valida DOI, indexación, despliegue ni autoría.")

if __name__=="__main__":
    try: comprobar()
    except (AssertionError,KeyError,IndexError) as error:
        print(f"VALIDACIÓN FALLIDA: {error}",file=sys.stderr)
        raise SystemExit(1)
