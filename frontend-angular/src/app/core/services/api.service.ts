import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../config/api.config';
import {
  CambioEstadoSesion,
  Participante,
  Registro,
  RegistroEntrada,
  Salud,
  Sesion,
  LecturaIoT
} from '../models/api.models';
import { AutenticacionService } from './autenticacion.service';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly autenticacion = inject(AutenticacionService);

  consultarSalud(): Observable<Salud> {
    return this.http.get<Salud>(`${API_BASE_URL}/health`);
  }

  listarSesiones(): Observable<Sesion[]> {
    const url = `${API_BASE_URL}/sesiones`;
    return this.http.get<Sesion[]>(url, this.opcionesProtegidas(url));
  }

  listarParticipantesActivos(): Observable<Participante[]> {
    const url = `${API_BASE_URL}/participantes`;
    return this.http.get<Participante[]>(url, this.opcionesProtegidas(url));
  }

  listarRegistros(): Observable<Registro[]> {
    const url = `${API_BASE_URL}/registros`;
    return this.http.get<Registro[]>(url, this.opcionesProtegidas(url));
  }

  listarTelemetria(sesionId: number): Observable<LecturaIoT[]> {
    const url = `${API_BASE_URL}/telemetria`;
    return this.http.get<LecturaIoT[]>(url, { ...this.opcionesProtegidas(url), params: { sesionId } });
  }

  registrarEntrada(solicitud: RegistroEntrada): Observable<Registro> {
    const url = `${API_BASE_URL}/registros`;
    return this.http.post<Registro>(
      url,
      solicitud,
      this.opcionesProtegidas(url)
    );
  }

  cambiarEstadoSesion(
    idSesion: number,
    solicitud: CambioEstadoSesion
  ): Observable<Sesion> {
    const url = `${API_BASE_URL}/sesiones/${idSesion}/estado`;
    return this.http.patch<Sesion>(
      url,
      solicitud,
      this.opcionesProtegidas(url)
    );
  }

  private opcionesProtegidas(url: string): { headers?: HttpHeaders } {
    const headers = this.autenticacion.cabecerasParaOperacionProtegida(url);
    return headers ? { headers } : {};
  }
}
