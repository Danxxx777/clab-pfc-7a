package com.clab.reservas;

public class AgendaError extends RuntimeException {
    final int status;
    final String code;
    public AgendaError(int status, String code) { this.status = status; this.code = code; }
}
