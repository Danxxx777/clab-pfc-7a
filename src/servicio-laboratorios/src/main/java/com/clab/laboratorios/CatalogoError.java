package com.clab.laboratorios;

public class CatalogoError extends RuntimeException {
    private final int status;
    private final String code;
    public CatalogoError(int status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }
    public int status() { return status; }
    public String code() { return code; }
}
