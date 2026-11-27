#!/usr/bin/env python3
"""Comprueba P06 en los tres servicios Docker Compose y retira solo su proyecto temporal."""
import base64
import datetime as dt
import json
import os
from pathlib import Path
import secrets
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.request
import uuid

ROOT = Path(__file__).resolve().parents[1]
PROJECT = 'pr06-p06-compose-' + uuid.uuid4().hex[:10]
PORTS = {'PR06_FRONTEND_PORT': int(os.getenv('P06_FRONTEND_PORT', '4306')),
    'PR06_BACKEND_PORT': int(os.getenv('P06_BACKEND_PORT', '18086')),
    'PR06_DB_PORT': int(os.getenv('P06_DB_PORT', '55436'))}
DB_NAME = 'pr06_p06_compose_verify'
DB_USER = 'pr06_verify'
API_USER = 'p06_verificador'
DB_PASSWORD = secrets.token_urlsafe(20)
API_PASSWORD = secrets.token_urlsafe(20)
CONSULTOR_USER = 'p06_consultor'
CONSULTOR_PASSWORD = secrets.token_urlsafe(20)

for port in PORTS.values():
    with socket.socket() as sock:
        try:
            sock.bind(('127.0.0.1', port))
        except OSError as error:
            raise SystemExit(f'Puerto local {port} ocupado; no se inició Compose') from error

with tempfile.TemporaryDirectory(prefix='pr06-p06-compose-') as tmp_dir:
    tmp = Path(tmp_dir)
    EVIDENCE = tmp
    env_file = tmp / 'compose.env'
    values = {**PORTS, 'PR06_DOCKER_DB_NAME': DB_NAME, 'PR06_DOCKER_DB_USER': DB_USER,
        'PR06_DOCKER_DB_PASSWORD': DB_PASSWORD, 'PR06_DOCKER_BASIC_USER': API_USER,
        'PR06_DOCKER_BASIC_PASSWORD': API_PASSWORD,
        'PR06_DOCKER_CONSULTOR_USER': CONSULTOR_USER,
        'PR06_DOCKER_CONSULTOR_PASSWORD': CONSULTOR_PASSWORD}
    env_file.write_text(''.join(f'{key}={value}\n' for key, value in values.items()))
    env_file.chmod(0o600)
    compose = ['docker', 'compose', '-p', PROJECT, '--env-file', str(env_file)]
    def run(args, **kwargs):
        return subprocess.run([str(x) for x in args], cwd=ROOT, check=True, **kwargs)

    def http(method, path, body=None, authenticated=False, consultor=False):
        headers = {'Content-Type': 'application/json'}
        if authenticated or consultor:
            user, password = (CONSULTOR_USER, CONSULTOR_PASSWORD) if consultor else (API_USER, API_PASSWORD)
            encoded = base64.b64encode(f'{user}:{password}'.encode()).decode()
            headers['Authorization'] = 'Basic ' + encoded
        request = urllib.request.Request(f'http://127.0.0.1:{PORTS["PR06_FRONTEND_PORT"]}' + path,
            data=json.dumps(body).encode() if body is not None else None,
            headers=headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=8) as response:
                comprobar_cabeceras(response.headers)
                return response.status, json.load(response)
        except urllib.error.HTTPError as error:
            comprobar_cabeceras(error.headers)
            return error.code, json.load(error)

    def comprobar_cabeceras(headers):
        assert headers.get('X-Content-Type-Options') == 'nosniff'
        assert headers.get('X-Frame-Options') == 'DENY'
        assert headers.get('Referrer-Policy') == 'no-referrer'
        assert headers.get('Permissions-Policy') == 'camera=(), microphone=(), geolocation=()'
        csp = headers.get('Content-Security-Policy', '')
        assert "script-src 'self'" in csp and "frame-ancestors 'none'" in csp
        assert headers.get('Strict-Transport-Security') is None

    def comprobar_frontend():
        url = f'http://127.0.0.1:{PORTS["PR06_FRONTEND_PORT"]}/'
        with urllib.request.urlopen(url, timeout=8) as response:
            comprobar_cabeceras(response.headers)
            assert b'<app-root>' in response.read()
        request = urllib.request.Request(url + 'api/health', headers={'Origin': 'https://externo.example'})
        with urllib.request.urlopen(request, timeout=8) as response:
            comprobar_cabeceras(response.headers)
            assert response.headers.get('Access-Control-Allow-Origin') is None

    try:
        with (tmp / 'build.log').open('w') as build_log:
            run(compose + ['up', '-d', '--build'], stdout=build_log, stderr=subprocess.STDOUT)
        for _ in range(100):
            try:
                health = http('GET', '/api/health')
                if health[0] == 200:
                    break
            except (urllib.error.URLError, TimeoutError, ConnectionResetError,
                    json.JSONDecodeError):
                pass
            time.sleep(1)
        else:
            raise RuntimeError('Frontend/API no alcanzaron salud HTTP 200')

        comprobar_frontend()

        anonimo = http('GET', '/api/sesiones')
        consulta = http('GET', '/api/sesiones', consultor=True)
        count_command = compose + ['exec', '-T', 'db', 'psql', '-U', DB_USER, '-d', DB_NAME,
            '-tAc', 'SELECT COUNT(*) FROM registro']
        registros_antes = run(count_command, capture_output=True, text=True).stdout.strip()
        denegada = http('POST', '/api/registros', {'idSesion': 1, 'idParticipante': 1, 'tipoRegistro': 'ENTRADA'}, consultor=True)
        registros_despues = run(count_command, capture_output=True, text=True).stdout.strip()
        assert anonimo[0] == 401 and consulta[0] == 200 and denegada[0] == 403
        assert registros_antes == registros_despues

        # La petición entra por Nginx y cruza API, reglas, JPA/JDBC y PostgreSQL.
        lectura = {'idDispositivo': 1, 'idSesion': 1,
            'fechaHora': dt.datetime.now(dt.timezone.utc).isoformat(),
            'variable': 'AFORO', 'unidad': 'personas', 'valor': 26, 'origen': 'SIMULADOR_HTTP'}
        sin_clave = http('POST', '/api/telemetria', lectura)
        invalida = http('POST', '/api/telemetria', {**lectura, 'valor': 101}, True)
        extensa = http('POST', '/api/telemetria', {**lectura, 'variable': 'A' * 21}, True)
        creada = http('POST', '/api/telemetria', lectura, True)
        historial = http('GET', '/api/telemetria?sesionId=1', authenticated=True)
        sql = run(compose + ['exec', '-T', 'db', 'psql', '-U', DB_USER, '-d', DB_NAME,
            '-tAc', 'SELECT COUNT(*) FROM lectura_iot WHERE id_sesion=1'],
            capture_output=True, text=True).stdout.strip()
        version = run(compose + ['exec', '-T', 'db', 'psql', '-U', DB_USER, '-d', DB_NAME,
            '-tAc', 'SHOW server_version'], capture_output=True, text=True).stdout.strip()
        assert sin_clave[0] == 401 and invalida[0] == 400 and extensa[0] == 400 and creada[0] == 201
        assert extensa[1]['codigo'] == 'DATOS_INVALIDOS'
        assert historial[0] == 200 and len(historial[1]) == 1 and int(sql) == 1
        assert creada[1]['alerta'] == 'AFORO_ALTO' and version.startswith('16.')

        browser_config = {'url': f'http://127.0.0.1:{PORTS["PR06_FRONTEND_PORT"]}/telemetria', 'user': CONSULTOR_USER,
            'password': CONSULTOR_PASSWORD, 'profile': str(tmp / 'chrome'),
            'screenshot': str(EVIDENCE / 'compose.png')}
        run(['node', ROOT / 'scripts/verify-p06-browser.cjs'], input=json.dumps(browser_config), text=True)
        result = {'modo': 'Docker Compose completo', 'servicios': ['frontend', 'backend', 'db'],
            'postgresVersion': version, 'salud': health, 'sinAutenticacion': sin_clave[0],
            'valorFueraDeRango': invalida[0], 'lecturaValida': creada,
            'historial': historial, 'filasPostgreSQL': int(sql),
            'captura': 'P06_EQUIPO_DSW-E06-compose.png'}
        (EVIDENCE / 'P06_EQUIPO_DSW-E06-compose.json').write_text(
            json.dumps(result, ensure_ascii=False, indent=2))
        print(f'VERIFICADO Compose: salud=200, sesiones anónimo=401, consultor=200, escritura consultor=403, telemetría operador=201 y consulta=200, PostgreSQL {version}')
    except (subprocess.CalledProcessError, RuntimeError):
        build_log = tmp / 'build.log'
        if build_log.exists():
            print('Últimas líneas del build Compose:')
            print('\n'.join(build_log.read_text(errors='replace').splitlines()[-35:]))
        logs = subprocess.run(compose + ['logs', '--no-color', '--tail', '25'],
            cwd=ROOT, capture_output=True, text=True)
        if logs.returncode == 0:
            print('Últimas líneas de servicios Compose:')
            print(logs.stdout[-4000:])
        raise
    finally:
        run(compose + ['down', '--remove-orphans'],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        volume = f'{PROJECT}_pr06_p05_postgres_data'
        inspected = subprocess.run(['docker', 'volume', 'inspect', volume, '--format',
            '{{ index .Labels "com.docker.compose.project" }}'], capture_output=True, text=True)
        if inspected.returncode == 0 and inspected.stdout.strip() == PROJECT:
            run(['docker', 'volume', 'rm', volume], stdout=subprocess.DEVNULL)
