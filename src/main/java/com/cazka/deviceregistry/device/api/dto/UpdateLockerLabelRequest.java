package com.cazka.deviceregistry.device.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UpdateLockerLabelRequest {

    @NotBlank(message = "Label locker wajib diisi")
    @Size(max = 50, message = "Label locker maksimal 50 karakter")
    private String label;

    public UpdateLockerLabelRequest() {}

    public UpdateLockerLabelRequest(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
