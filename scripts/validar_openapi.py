"""Valido OpenAPI, ejemplos y cobertura de diseño; no ejecuto endpoints."""
import argparse
from copy import deepcopy
from datetime import datetime
import json
from pathlib import Path
import sys

import yaml
from referencing import Registry, Resource
from referencing.jsonschema import DRAFT4
from openapi_schema_validator import OAS30Validator, oas30_format_checker
from openapi_spec_validator import validate

METHODS = {"get", "post", "put", "patch", "delete", "head", "options"}
EXPECTED_IMPLEMENTED = {
    ("get", "/health"),
    ("post", "/api/v1/auth/token"),
    ("post", "/api/v1/auth/renovaciones"),
    ("delete", "/api/v1/auth/sesion"),
    ("get", "/api/v1/laboratorios/info"),
    ("get", "/api/v1/reservas/comunicacion"),
    ("post", "/internal/auth/verificar"),
    ("get", "/api/v1/laboratorios"),
    ("post", "/api/v1/laboratorios"),
    ("get", "/api/v1/laboratorios/{laboratorioId}"),
    ("patch", "/api/v1/laboratorios/{laboratorioId}"),
    ("get", "/api/v1/reservas"),
    ("post", "/api/v1/reservas"),
    ("get", "/api/v1/reservas/{reservaId}"),
    ("get", "/api/v1/reservas/solicitudes"),
    ("get", "/api/v1/disponibilidades"),
    ("post", "/internal/academico/validar-reserva"),
}


def run(path):
    spec = yaml.safe_load(path.read_text(encoding="utf-8"))
    validate(spec)
    schema_uri = "https://clab.example/schemas/openapi-e2"

    def absolute_refs(value):
        if isinstance(value, list):
            return [absolute_refs(child) for child in value]
        if isinstance(value, dict):
            return {key: schema_uri + child if key == "$ref" and child.startswith("#/")
                    else absolute_refs(child) for key, child in value.items()}
        return value

    registry = Registry().with_resource(
        schema_uri, Resource.from_contents(absolute_refs(spec), default_specification=DRAFT4))
    counts = {"ejemplos": 0, "referencias": 0, "operaciones": 0}
    implemented = set()
    designed = []
    identifiers = set()
    covered = set()
    services = set()

    def resolve(value):
        while isinstance(value, dict) and "$ref" in value:
            pointer = value["$ref"]
            if not pointer.startswith("#/"):
                raise AssertionError("No permito referencias externas no versionadas: " + pointer)
            value = spec
            for part in pointer[2:].split("/"):
                value = value[part.replace("~1", "/").replace("~0", "~")]
        return value

    def check_example(value, schema):
        OAS30Validator(absolute_refs(schema), registry=registry,
                       format_checker=oas30_format_checker).validate(value)
        counts["ejemplos"] += 1

    def refs(value):
        if isinstance(value, dict):
            if "$ref" in value:
                resolve(value)
                counts["referencias"] += 1
            for child in value.values():
                refs(child)
        elif isinstance(value, list):
            for child in value:
                refs(child)

    refs(spec)
    for name, schema in spec["components"]["schemas"].items():
        if "example" in schema:
            check_example(schema["example"], {"$ref": "#/components/schemas/" + name})

    def media_examples(content):
        for media in content.values():
            schema = media.get("schema")
            assert schema, "Falta esquema"
            assert "example" in media or "examples" in media, "Falta ejemplo"
            if "example" in media:
                check_example(media["example"], schema)
            for example in media.get("examples", {}).values():
                check_example(resolve(example)["value"], schema)

    for path_name, item in spec["paths"].items():
        for method, op in item.items():
            if method not in METHODS:
                continue
            counts["operaciones"] += 1
            assert op["operationId"] not in identifiers, "operationId duplicado"
            identifiers.add(op["operationId"])
            assert op["x-estado"] in {"implementado", "diseñado"}
            if op["x-estado"] == "implementado":
                implemented.add((method, path_name))
            else:
                designed.append((method, path_name))
            assert op["x-exposicion"] in {"gateway", "interna"}
            assert op["x-servicio"] in {"gateway", "identidad", "laboratorios", "reservas", "informacion"}
            assert op["x-destino"] and op["x-permiso"]
            services.add(op["x-servicio"])
            rf = {v for v in op["x-requisitos"] if v.startswith("RF-")}
            hu = {v for v in op["x-requisitos"] if v.startswith("HU-")}
            assert {v.replace("RF-", "HU-") for v in rf} == hu, "RF/HU incoherentes"
            covered.update(rf)
            if path_name != "/health":
                assert rf, "Operación sin relación de requisito"
            security = op.get("security", spec.get("security", []))
            if op["x-exposicion"] == "interna":
                assert security == [{"bearerAuth": [], "internalKey": []}]
                assert op.get("servers"), "Falta destino interno"
            elif path_name not in {"/health", "/api/v1/auth/token", "/api/v1/auth/renovaciones"}:
                assert security == [{"bearerAuth": []}]
            for parameter in item.get("parameters", []) + op.get("parameters", []):
                parameter = resolve(parameter)
                assert "example" in parameter, "Parámetro sin ejemplo"
                check_example(parameter["example"], parameter["schema"])
            if "requestBody" in op:
                media_examples(resolve(op["requestBody"])["content"])
            assert any(code.startswith("2") for code in op["responses"]), "Falta éxito"
            for code, response in op["responses"].items():
                response = resolve(response)
                if code == "204":
                    assert "content" not in response
                elif "content" in response:
                    media_examples(response["content"])
                for header in response.get("headers", {}).values():
                    header = resolve(header)
                    assert "example" in header
                    check_example(header["example"], header["schema"])
            if path_name.startswith("/internal/v1/") and path_name.endswith("/cambios"):
                batch = op["responses"]["200"]["content"]["application/json"]["example"]
                for change in batch["items"]:
                    assert change["origen"] == op["x-servicio"], "Productor de cambios incorrecto"
                    assert change["tipo"] in spec["x-cambios-durables"]["tipos"][op["x-servicio"]]

    assert implemented == EXPECTED_IMPLEMENTED, "Cambió el inventario de rutas ejecutables"
    assert covered == {f"RF-{n:02d}" for n in range(1, 17)}, "Cobertura RF incompleta o inventada"
    assert {"identidad", "laboratorios", "reservas", "informacion"} <= services
    resilience = spec["paths"]["/api/v1/reservas"]["post"]["x-resiliencia"]["laboratorios"]
    assert resilience == {"connectTimeoutMs": 2000, "readTimeoutMs": 2000, "intentos": 1,
                           "error": 503, "escrituraReservaAnteFallo": False}, "Diferencia con ADR-004"
    reserve = spec["components"]["schemas"]["NuevaReserva"]["example"]
    assert datetime.fromisoformat(reserve["fin"]) > datetime.fromisoformat(reserve["inicio"])
    # Contrapruebas: valido que el esquema rechace datos estructuralmente inválidos.
    invalid = deepcopy(reserve)
    invalid.pop("laboratorioId")
    validator = OAS30Validator(absolute_refs(spec["components"]["schemas"]["NuevaReserva"]), registry=registry)
    assert list(validator.iter_errors(invalid)), "No rechaza laboratorio ausente"
    invalid = deepcopy(reserve)
    invalid["participantes"] = 0
    assert list(validator.iter_errors(invalid)), "No rechaza capacidad cero"
    assert list(validator.iter_errors({**reserve, "usuario": "propietario-inyectado"})), "Permite suplantar propietario"
    result = {
        "openapi": spec["openapi"], "version": spec["info"]["version"],
        "rutas": len(spec["paths"]), **counts,
        "implementadas": len(implemented), "diseñadas": len(designed), "requisitos_diseñados": len(covered),
        "contrapruebas_correctas": 3,
        "alcance": "Validación estática de contrato y ejemplos; no pruebo la implementación ni la integración.",
    }
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archivo", nargs="?", type=Path,
                        default=Path(__file__).resolve().parents[1] / "api/openapi.yaml")
    args = parser.parse_args()
    try:
        run(args.archivo)
    except Exception as error:
        print(f"VALIDACIÓN FALLIDA: {error}", file=sys.stderr)
        raise SystemExit(1)
