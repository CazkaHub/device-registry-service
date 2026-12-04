package com.cazka.deviceregistry.station.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateStationRequest {

    @NotBlank(message = "Nama station wajib diisi")
    @Size(max = 100, message = "Nama station maksimal 100 karakter")
    private String name;

    @NotBlank(message = "Alamat station wajib diisi")
    private String address;

    @Size(max = 30, message = "Timezone maksimal 30 karakter")
    private String timezone;
}
