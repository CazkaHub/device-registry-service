package com.cazka.deviceregistry.station.api.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateStationRequest {

    @Size(max = 100, message = "Nama station maksimal 100 karakter")
    private String name;

    private String address;
    private String status;
}
