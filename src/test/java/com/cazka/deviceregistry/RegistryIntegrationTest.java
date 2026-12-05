package com.cazka.deviceregistry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cazka.deviceregistry.audit.infrastructure.SpringDataRegistryAuditLogRepository;
import com.cazka.deviceregistry.common.exception.AwsIotOperationException;
import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.PemCredentialValidator;
import com.cazka.deviceregistry.device.infrastructure.SpringDataDeviceRepository;
import com.cazka.deviceregistry.locker.infrastructure.SpringDataLockerRepository;
import com.cazka.deviceregistry.station.infrastructure.SpringDataStationRepository;
import com.cazka.deviceregistry.support.TestJwtSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class RegistryIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SpringDataRegistryAuditLogRepository auditLogRepository;
    @Autowired private SpringDataDeviceRepository deviceRepository;
    @Autowired private SpringDataLockerRepository lockerRepository;
    @Autowired private SpringDataStationRepository stationRepository;

    @MockitoBean private AwsIotControlPlanePort awsIotControlPlane;

    private final UUID ownerId = UUID.randomUUID();
    private final UUID operatorId = UUID.randomUUID();
    private String ownerToken;
    private String operatorToken;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("cazka.security.jwt.public-key", TestJwtSupport::publicKeyPem);
    }

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        deviceRepository.deleteAll();
        lockerRepository.deleteAll();
        stationRepository.deleteAll();

        ownerToken = TestJwtSupport.signAccessToken(ownerId, "owner@cazka.id", "OWNER");
        operatorToken = TestJwtSupport.signAccessToken(operatorId, "operator@cazka.id", "OPERATOR");

        when(awsIotControlPlane.provisionDevice(any(UUID.class)))
                .thenAnswer(invocation -> {
                    UUID deviceId = invocation.getArgument(0);
                    return new ProvisionedIotDevice(
                            "cazka-esp32-" + deviceId,
                            "cert-id-" + deviceId,
                            "arn:aws:iot:ap-southeast-1:123456789012:cert/" + deviceId,
                            "ChargeLocker-Device-Policy",
                            "-----BEGIN CERTIFICATE-----\nMOCK_CERT\n-----END CERTIFICATE-----",
                            "-----BEGIN RSA PRIVATE KEY-----\nMOCK_KEY\n-----END RSA PRIVATE KEY-----");
                });
        doNothing().when(awsIotControlPlane).revokeCertificate(anyString());
        doNothing().when(awsIotControlPlane).cleanupProvisionedDevice(any());
    }

    @Test
    void stationCrudAndRbacEnforcementWorkAsExpected() throws Exception {
        // OPERATOR cannot create station
        mockMvc.perform(
                        post("/api/v1/stations")
                                .header("Authorization", "Bearer " + operatorToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"name":"Station A","address":"Jl. Sudirman 1"}
                                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN_ROLE"));

        // OWNER creates station
        MvcResult createResult =
                mockMvc.perform(
                                post("/api/v1/stations")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .header("X-Request-Id", "req-station-001")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"name":"Station Mall ABC","address":"Jl. Thamrin No. 10"}
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(header().string("X-Request-Id", "req-station-001"))
                        .andExpect(jsonPath("$.code").value("STATION_CREATED"))
                        .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                        .andExpect(jsonPath("$.data.timezone").value("Asia/Jakarta"))
                        .andReturn();

        String stationId =
                objectMapper
                        .readTree(createResult.getResponse().getContentAsString())
                        .path("data")
                        .path("id")
                        .asString();

        // OPERATOR can list stations
        mockMvc.perform(get("/api/v1/stations").header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data[0].id").value(stationId))
                .andExpect(jsonPath("$.meta.totalItems").value(1));

        // OWNER updates station
        mockMvc.perform(
                        patch("/api/v1/stations/" + stationId)
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"name":"Station Mall ABC Renovated","status":"INACTIVE"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("STATION_UPDATED"))
                .andExpect(jsonPath("$.data.name").value("Station Mall ABC Renovated"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void provisionLockerReplaceAndRevokeDeviceLifecycleAndAuditWork() throws Exception {
        String stationId = createStation("Station Kampus", "Jl. Pendidikan No. 5");

        // Provision locker L-01
        MvcResult provResult =
                mockMvc.perform(
                                post("/api/v1/stations/" + stationId + "/lockers")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"label":"L-01"}
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.code").value("LOCKER_PROVISIONED"))
                        .andExpect(jsonPath("$.data.locker.label").value("L-01"))
                        .andExpect(jsonPath("$.data.device.status").value("ACTIVE"))
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.awsThingName")
                                        .value(org.hamcrest.Matchers.startsWith("cazka-esp32-")))
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.mqttBrokerEndpoint")
                                        .value("test-ats.iot.ap-southeast-1.amazonaws.com"))
                        .andExpect(jsonPath("$.data.oneTimeCredentialsBundle.mqttPort").value(8883))
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.rootCaPem").isNotEmpty())
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.deviceCertificatePem")
                                        .isNotEmpty())
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.privateKeyPem")
                                        .isNotEmpty())
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.certPem").doesNotExist())
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.privKey").doesNotExist())
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.iotEndpoint")
                                        .doesNotExist())
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.deviceId").doesNotExist())
                        .andReturn();

        JsonNode provData =
                objectMapper.readTree(provResult.getResponse().getContentAsString()).path("data");
        String rootCaPem = provData.path("oneTimeCredentialsBundle").path("rootCaPem").asString();
        assertThat(
                        PemCredentialValidator.parseAndValidateX509Certificate(rootCaPem)
                                .getSubjectX500Principal()
                                .getName())
                .contains("CN=Amazon Root CA 1");
        String lockerId = provData.path("locker").path("lockerId").asString();
        String firstDeviceId = provData.path("device").path("deviceId").asString();

        // Duplicate label rejected
        mockMvc.perform(
                        post("/api/v1/stations/" + stationId + "/lockers")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"label":"L-01"}
                                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_DUPLICATE_LOCKER_LABEL"));

        // OPERATOR can list lockers
        mockMvc.perform(
                        get("/api/v1/stations/" + stationId + "/lockers")
                                .header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].lockerId").value(lockerId))
                .andExpect(jsonPath("$.data[0].activeDevice.deviceId").value(firstDeviceId));

        // Update locker label
        mockMvc.perform(
                        patch("/api/v1/lockers/" + lockerId)
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"label":"L-01A"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("LOCKER_UPDATED"))
                .andExpect(jsonPath("$.data.label").value("L-01A"));

        // Replace device
        MvcResult replaceResult =
                mockMvc.perform(
                                post("/api/v1/lockers/" + lockerId + "/replace-device")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"reason":"REPLACED_BROKEN"}
                                                """))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value("DEVICE_REPLACED"))
                        .andExpect(jsonPath("$.data.revokedDeviceId").value(firstDeviceId))
                        .andExpect(jsonPath("$.data.newDevice.status").value("ACTIVE"))
                        .andExpect(
                                jsonPath("$.data.oneTimeCredentialsBundle.privateKeyPem")
                                        .isNotEmpty())
                        .andReturn();

        String secondDeviceId =
                objectMapper
                        .readTree(replaceResult.getResponse().getContentAsString())
                        .path("data")
                        .path("newDevice")
                        .path("deviceId")
                        .asString();
        assertThat(secondDeviceId).isNotEqualTo(firstDeviceId);
        verify(awsIotControlPlane).revokeCertificate("cert-id-" + firstDeviceId);

        // Revoke second device
        mockMvc.perform(
                        post("/api/v1/devices/" + secondDeviceId + "/revoke")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"reason":"LOST_OR_STOLEN"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("DEVICE_REVOKED"))
                .andExpect(jsonPath("$.data.status").value("REVOKED"))
                .andExpect(jsonPath("$.data.revokedReason").value("LOST_OR_STOLEN"));

        // Double revoke returns 409
        mockMvc.perform(
                        post("/api/v1/devices/" + secondDeviceId + "/revoke")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"reason":"LOST_OR_STOLEN"}
                                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_DEVICE_ALREADY_REVOKED"));

        // Audit log readable by OWNER, forbidden for OPERATOR
        mockMvc.perform(
                        get("/api/v1/registry/audit-logs")
                                .header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN_ROLE"));

        mockMvc.perform(
                        get("/api/v1/registry/audit-logs?targetType=DEVICE")
                                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.meta.totalItems").value(2));
    }

    @Test
    void internalDeviceContextAndServiceStatusUpdateWorkForAllRejectionRules() throws Exception {
        String stationId = createStation("Station Stasiun", "Jl. Merdeka No. 1");

        MvcResult provResult =
                mockMvc.perform(
                                post("/api/v1/stations/" + stationId + "/lockers")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"label":"L-02"}
                                                """))
                        .andExpect(status().isCreated())
                        .andReturn();

        JsonNode provData =
                objectMapper.readTree(provResult.getResponse().getContentAsString()).path("data");
        String lockerId = provData.path("locker").path("lockerId").asString();
        String deviceId = provData.path("device").path("deviceId").asString();

        // Unknown device -> 404 ERR_UNKNOWN_DEVICE
        mockMvc.perform(get("/internal/v1/devices/" + UUID.randomUUID() + "/context"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_UNKNOWN_DEVICE"));

        // Active everything -> isAllowedToTransact = true
        mockMvc.perform(get("/internal/v1/devices/" + deviceId + "/context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isAllowedToTransact").value(true))
                .andExpect(jsonPath("$.lockerLabel").value("L-02"));

        // Set locker OOS via INT-REG-02 -> REJECTED_LOCKER_OOS
        mockMvc.perform(
                        patch("/internal/v1/lockers/" + lockerId + "/service-status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "status": "OUT_OF_SERVICE",
                                          "reason": "Relay macet",
                                          "actorUserId": "%s"
                                        }
                                        """
                                                .formatted(operatorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_OF_SERVICE"));

        mockMvc.perform(get("/internal/v1/devices/" + deviceId + "/context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isAllowedToTransact").value(false))
                .andExpect(jsonPath("$.rejectionCode").value("REJECTED_LOCKER_OOS"));

        // Restore locker ACTIVE, deactivate station -> REJECTED_STATION_INACTIVE
        mockMvc.perform(
                        patch("/internal/v1/lockers/" + lockerId + "/service-status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "status": "ACTIVE",
                                          "actorUserId": "%s"
                                        }
                                        """
                                                .formatted(operatorId)))
                .andExpect(status().isOk());

        mockMvc.perform(
                        patch("/api/v1/stations/" + stationId)
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"status":"INACTIVE"}
                                        """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/internal/v1/devices/" + deviceId + "/context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isAllowedToTransact").value(false))
                .andExpect(jsonPath("$.rejectionCode").value("REJECTED_STATION_INACTIVE"));

        // Revoke device -> REJECTED_DEVICE_REVOKED takes precedence
        mockMvc.perform(
                        post("/api/v1/devices/" + deviceId + "/revoke")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"reason":"SECRET_KEY_MISSED"}
                                        """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/internal/v1/devices/" + deviceId + "/context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isAllowedToTransact").value(false))
                .andExpect(jsonPath("$.rejectionCode").value("REJECTED_DEVICE_REVOKED"));
    }

    @Test
    void replaceDeviceKeepsOldRevokedWhenAwsProvisionFails() throws Exception {
        String stationId = createStation("Station Failover", "Jl. Gatot Subroto");

        MvcResult provResult =
                mockMvc.perform(
                                post("/api/v1/stations/" + stationId + "/lockers")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"label":"L-09"}
                                                """))
                        .andExpect(status().isCreated())
                        .andReturn();

        JsonNode provData =
                objectMapper.readTree(provResult.getResponse().getContentAsString()).path("data");
        String lockerId = provData.path("locker").path("lockerId").asString();
        String oldDeviceId = provData.path("device").path("deviceId").asString();

        when(awsIotControlPlane.provisionDevice(any(UUID.class)))
                .thenThrow(new AwsIotOperationException("ERR_AWS_IOT_SYNC_FAILED", "AWS timeout"));

        mockMvc.perform(
                        post("/api/v1/lockers/" + lockerId + "/replace-device")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"reason":"REPLACED_BROKEN"}
                                        """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("ERR_AWS_IOT_SYNC_FAILED"));

        // Old device stays REVOKED in DB
        mockMvc.perform(get("/internal/v1/devices/" + oldDeviceId + "/context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deviceStatus").value("REVOKED"))
                .andExpect(jsonPath("$.lockerStatus").value("OUT_OF_SERVICE"))
                .andExpect(jsonPath("$.isAllowedToTransact").value(false))
                .andExpect(jsonPath("$.rejectionCode").value("REJECTED_DEVICE_REVOKED"));
    }

    @Test
    void revokeDevicePreservesOutOfServiceAndExposesLatestDeviceStatus() throws Exception {
        String stationId = createStation("Station OOS Revoke", "Jl. Sudirman No. 10");

        // Locker 1: set OUT_OF_SERVICE first, then revoke its device
        MvcResult oosProv =
                mockMvc.perform(
                                post("/api/v1/stations/" + stationId + "/lockers")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"label":"L-OOS"}
                                                """))
                        .andExpect(status().isCreated())
                        .andReturn();
        JsonNode oosData =
                objectMapper.readTree(oosProv.getResponse().getContentAsString()).path("data");
        String oosLockerId = oosData.path("locker").path("lockerId").asString();
        String oosDeviceId = oosData.path("device").path("deviceId").asString();

        mockMvc.perform(
                        patch("/internal/v1/lockers/" + oosLockerId + "/service-status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "status": "OUT_OF_SERVICE",
                                          "reason": "Relay macet",
                                          "actorUserId": "%s"
                                        }
                                        """
                                                .formatted(operatorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_OF_SERVICE"));

        mockMvc.perform(
                        post("/api/v1/devices/" + oosDeviceId + "/revoke")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"reason":"REPLACED_BROKEN"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));

        // Locker 2: ACTIVE locker whose device is revoked should transition to OUT_OF_SERVICE
        MvcResult activeProv =
                mockMvc.perform(
                                post("/api/v1/stations/" + stationId + "/lockers")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"label":"L-ACT"}
                                                """))
                        .andExpect(status().isCreated())
                        .andReturn();
        JsonNode activeData =
                objectMapper.readTree(activeProv.getResponse().getContentAsString()).path("data");
        String activeLockerId = activeData.path("locker").path("lockerId").asString();
        String activeDeviceId = activeData.path("device").path("deviceId").asString();

        mockMvc.perform(
                        post("/api/v1/devices/" + activeDeviceId + "/revoke")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"reason":"LOST_OR_STOLEN"}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));

        MvcResult listResult =
                mockMvc.perform(
                                get("/api/v1/stations/" + stationId + "/lockers")
                                        .header("Authorization", "Bearer " + ownerToken))
                        .andExpect(status().isOk())
                        .andReturn();

        JsonNode lockers =
                objectMapper.readTree(listResult.getResponse().getContentAsString()).path("data");
        assertThat(lockers).hasSize(2);

        JsonNode oosLockerNode = null;
        JsonNode activeLockerNode = null;
        for (JsonNode node : lockers) {
            if (oosLockerId.equals(node.path("lockerId").asString())) {
                oosLockerNode = node;
            } else if (activeLockerId.equals(node.path("lockerId").asString())) {
                activeLockerNode = node;
            }
        }

        assertThat(oosLockerNode).isNotNull();
        assertThat(oosLockerNode.path("status").asString()).isEqualTo("OUT_OF_SERVICE");
        assertThat(oosLockerNode.path("outOfServiceReason").asString()).isEqualTo("Relay macet");
        assertThat(oosLockerNode.path("activeDevice").isNull()).isTrue();
        assertThat(oosLockerNode.path("latestDevice").path("deviceId").asString())
                .isEqualTo(oosDeviceId);
        assertThat(oosLockerNode.path("latestDevice").path("status").asString())
                .isEqualTo("REVOKED");

        assertThat(activeLockerNode).isNotNull();
        assertThat(activeLockerNode.path("status").asString()).isEqualTo("OUT_OF_SERVICE");
        assertThat(activeLockerNode.path("outOfServiceReason").asString())
                .isEqualTo("Device revoked: LOST_OR_STOLEN");
        assertThat(activeLockerNode.path("activeDevice").isNull()).isTrue();
        assertThat(activeLockerNode.path("latestDevice").path("deviceId").asString())
                .isEqualTo(activeDeviceId);
        assertThat(activeLockerNode.path("latestDevice").path("status").asString())
                .isEqualTo("REVOKED");
    }

    private String createStation(String name, String address) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/stations")
                                        .header("Authorization", "Bearer " + ownerToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"name":"%s","address":"%s"}
                                                """
                                                        .formatted(name, address)))
                        .andExpect(status().isCreated())
                        .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("id")
                .asString();
    }
}
