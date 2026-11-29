package com.cazka.deviceregistry.station.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateStationRequest {

    @NotBlank(message = "Nama station wajib diisi")
    @Size(max = 100, message = "Nama station maksimal 100 karakter")
    private String name;

    @NotBlank(message = "Alamat station wajib diisi")
    private String address;

    @Size(max = 30, message = "Timezone maksimal 30 karakter")
    private String timezone;

    public CreateStationRequest() {}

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

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }
}
