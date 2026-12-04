package com.cazka.deviceregistry.device.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLockerLabelRequest {

    @NotBlank(message = "Label locker wajib diisi")
    @Size(max = 50, message = "Label locker maksimal 50 karakter")
    private String label;
}
