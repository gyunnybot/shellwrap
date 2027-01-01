package com.gyunnybot.shellwrap_server.analysis.exception;

public class UnsupportedNormalizerVersionException extends RuntimeException {

    private final int version;

    public UnsupportedNormalizerVersionException(int version) {
        super("지원하지 않는 normalizerVersion입니다: " + version);
        this.version = version;
    }

    public int getVersion() {
        return version;
    }
}
