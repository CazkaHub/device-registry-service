package com.cazka.deviceregistry.station.api.dto;

import jakarta.validation.constraints.Size;

public class UpdateStationRequest {

    @Size(max = 100, message = "Nama station maksimal 100 karakter")
    private String name;

    private String address;
    private String status;

    public UpdateStationRequest() {}

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
