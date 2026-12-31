package com.github.vzakharchenko.radius.models.file;

public class CoASettingsModel {
    private int port;
    private boolean useCoA;
    private String retention;

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public boolean isUseCoA() {
        return useCoA;
    }

    public void setUseCoA(boolean useCoA) {
        this.useCoA = useCoA;
    }

    /**
     * @return how long ended sessions are kept, as an ISO-8601 duration such as "P30D"
     */
    public String getRetention() {
        return retention;
    }

    public void setRetention(String retention) {
        this.retention = retention;
    }
}
