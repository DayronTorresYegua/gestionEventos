"""Ejecuta la colección de seguridad contra la API local con el perfil dev."""

import argparse
import json
import os
import secrets
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


def peticion(base, metodo, ruta, esperado, datos=None, token=None):
    cabeceras = {"Accept": "application/json"}
    cuerpo = None
    if datos is not None:
        cabeceras["Content-Type"] = "application/json"
        cuerpo = json.dumps(datos).encode("utf-8")
    if token:
        cabeceras["Authorization"] = f"Bearer {token}"

    solicitud = Request(base + ruta, data=cuerpo, headers=cabeceras, method=metodo)
    try:
        respuesta = urlopen(solicitud, timeout=5)
    except HTTPError as error:
        respuesta = error
    with respuesta:
        if respuesta.code != esperado:
            raise SystemExit(f"{metodo} {ruta}: esperado {esperado}, recibido {respuesta.code}")
        contenido = respuesta.read()
        print(f"{metodo:<6} {ruta:<32} {respuesta.code}")
        return json.loads(contenido) if contenido else None


def verificar(base, password_organizador):
    sufijo = secrets.token_hex(4)
    participante = {"username": f"participante-{sufijo}", "password": secrets.token_urlsafe(24)}
    organizador = {
        "username": os.environ.get("APP_AUTH_DEV_ORGANIZER_USERNAME", "organizador-demo"),
        "password": password_organizador,
    }

    peticion(base, "POST", "/auth/register", 201, participante)
    token_lector = peticion(base, "POST", "/auth/login", 200, participante)["token"]
    token_gestor = peticion(base, "POST", "/auth/login", 200, organizador)["token"]
    cuenta = peticion(base, "GET", "/auth/me", 200, token=token_gestor)
    if cuenta["rol"] != "ORGANIZADOR":
        raise SystemExit("La cuenta de desarrollo debe tener el rol ORGANIZADOR")

    peticion(base, "GET", "/api/v1/eventos", 401)
    peticion(base, "GET", "/api/v1/eventos", 200, token=token_lector)
    organizador_evento = peticion(base, "POST", "/api/v1/organizadores", 201,
                                 {"nombre": f"Organización {sufijo}"}, token_gestor)["id"]
    datos_evento = {"nombre": f"Evento {sufijo}", "descripcion": "Prueba local", "organizadorId": organizador_evento}
    peticion(base, "POST", "/api/v1/eventos", 403, datos_evento, token_lector)
    evento = peticion(base, "POST", "/api/v1/eventos", 201, datos_evento, token_gestor)
    ruta_detalle = f"/api/v1/eventos/id/{evento['id']}"
    ruta_cambio = f"/api/v1/eventos/{evento['id']}"
    peticion(base, "GET", ruta_detalle, 200, token=token_lector)
    peticion(base, "PUT", ruta_cambio, 200, datos_evento | {"nombre": f"Evento editado {sufijo}"}, token_gestor)
    peticion(base, "DELETE", ruta_cambio, 204, token=token_gestor)
    peticion(base, "GET", ruta_detalle, 404, token=token_lector)
    peticion(base, "POST", "/auth/logout", 204, token=token_gestor)
    peticion(base, "GET", "/auth/me", 401, token=token_gestor)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8080, help="puerto HTTP de la API local")
    args = parser.parse_args()
    password = os.environ.get("APP_AUTH_DEV_ORGANIZER_PASSWORD")
    if not password:
        parser.error("define APP_AUTH_DEV_ORGANIZER_PASSWORD con el valor usado al arrancar la API")
    try:
        verificar(f"http://127.0.0.1:{args.port}", password)
    except URLError as error:
        raise SystemExit(f"No se pudo conectar a la API local: {error.reason}") from error


if __name__ == "__main__":
    main()
