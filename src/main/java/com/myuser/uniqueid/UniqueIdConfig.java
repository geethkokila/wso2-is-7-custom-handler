package com.myuser.uniqueid;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Properties;

public final class UniqueIdConfig {

    private static final String DEFAULT_FILE_NAME = "uniqueid.properties";
    private static volatile UniqueIdConfig INSTANCE;

    public static final String EVT_POST_ADD_USER = "POST_ADD_USER";

    private static final String K_TARGET_TENANT = "uniqueid.targetTenant";
    private static final String K_CLAIM_EXTERNAL_ID = "uniqueid.claim.externalId";
    private static final String K_CLAIM_EXT_EXTERNAL_ID = "uniqueid.claim.extendedExternalId";
    private static final String K_SECONDARY_DOMAIN = "uniqueid.secondaryUserstoreDomain";

    // NEW preferred key (Carbon datasource id/name in deployment.toml)
    private static final String K_ALLOCATOR_DS_NAME = "uniqueid.allocatorDatasourceName";

    // Backward compatible key (old)
    private static final String K_ALLOCATOR_DS_JNDI = "uniqueid.allocatorDatasourceJndi";

    private static final String K_START_BASELINE = "uniqueid.startBaseline";

    private static final String D_TARGET_TENANT = "my.uen";
    private static final String D_CLAIM_EXTERNAL_ID = "http://wso2.org/claims/externalid";
    private static final String D_CLAIM_EXT_EXTERNAL_ID = "http://wso2.org/claims/extendedExternalId";
    private static final String D_SECONDARY_DOMAIN = "SECONDARY";
    private static final String D_ALLOCATOR_DS_NAME = "WSO2_CARBON_DB";
    private static final long   D_START_BASELINE = 100000L;

    private final String targetTenant;
    private final String claimExternalId;
    private final String claimExtendedExternalId;
    private final String secondaryUserstoreDomain;
    private final String allocatorDatasourceName;
    private final long startBaseline;

    private UniqueIdConfig(String targetTenant,
                           String claimExternalId,
                           String claimExtendedExternalId,
                           String secondaryUserstoreDomain,
                           String allocatorDatasourceName,
                           long startBaseline) {
        this.targetTenant = targetTenant;
        this.claimExternalId = claimExternalId;
        this.claimExtendedExternalId = claimExtendedExternalId;
        this.secondaryUserstoreDomain = secondaryUserstoreDomain;
        this.allocatorDatasourceName = allocatorDatasourceName;
        this.startBaseline = startBaseline;
    }

    public static UniqueIdConfig get() {
        UniqueIdConfig local = INSTANCE;
        if (local == null) {
            synchronized (UniqueIdConfig.class) {
                local = INSTANCE;
                if (local == null) {
                    INSTANCE = local = load();
                }
            }
        }
        return local;
    }

    private static UniqueIdConfig load() {
        Properties p = new Properties();
        Path path = resolveConfigPath();

        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                p.load(in);
                System.out.println("### UniqueID loaded config from: " + path);
            } catch (IOException e) {
                System.err.println("### UniqueID failed to load config from: " + path);
                e.printStackTrace();
            }
        } else {
            System.out.println("### UniqueID config not found at: " + path + " (using defaults)");
        }

        String targetTenant = getStr(p, K_TARGET_TENANT, D_TARGET_TENANT);
        String claimExternalId = getStr(p, K_CLAIM_EXTERNAL_ID, D_CLAIM_EXTERNAL_ID);
        String claimExtendedExternalId = getStr(p, K_CLAIM_EXT_EXTERNAL_ID, D_CLAIM_EXT_EXTERNAL_ID);
        String secondaryDomain = getStr(p, K_SECONDARY_DOMAIN, D_SECONDARY_DOMAIN);

        // Prefer allocatorDatasourceName; fallback to allocatorDatasourceJndi if name not present
        String dsName = p.getProperty(K_ALLOCATOR_DS_NAME);
        if (dsName == null || dsName.trim().isEmpty()) {
            dsName = getStr(p, K_ALLOCATOR_DS_JNDI, D_ALLOCATOR_DS_NAME);
        } else {
            dsName = dsName.trim();
        }

        long baseline = getLong(p, K_START_BASELINE, D_START_BASELINE);

        UniqueIdConfig cfg = new UniqueIdConfig(
                targetTenant, claimExternalId, claimExtendedExternalId,
                secondaryDomain, dsName, baseline
        );

        System.out.println("### UniqueID effective config: " + cfg);
        return cfg;
    }

    private static String getStr(Properties p, String key, String def) {
        String v = p.getProperty(key);
        return (v == null || v.trim().isEmpty()) ? def : v.trim();
    }

    private static long getLong(Properties p, String key, long def) {
        String v = p.getProperty(key);
        if (v == null || v.trim().isEmpty()) return def;
        try { return Long.parseLong(v.trim()); } catch (Exception ignore) { return def; }
    }

    private static Path resolveConfigPath() {
        String override = System.getProperty("uniqueid.config");
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override).toAbsolutePath().normalize();
        }

        String carbonHome = System.getProperty("carbon.home");
        if (carbonHome != null && !carbonHome.trim().isEmpty()) {
            return Paths.get(carbonHome, "repository", "conf", DEFAULT_FILE_NAME)
                    .toAbsolutePath().normalize();
        }

        return Paths.get(DEFAULT_FILE_NAME).toAbsolutePath().normalize();
    }

    public String getTargetTenant() { return targetTenant; }
    public String getClaimExternalId() { return claimExternalId; }
    public String getClaimExtendedExternalId() { return claimExtendedExternalId; }
    public String getSecondaryUserstoreDomain() { return secondaryUserstoreDomain; }
    public String getAllocatorDatasourceName() { return allocatorDatasourceName; }
    public long getStartBaseline() { return startBaseline; }

    @Override
    public String toString() {
        return "UniqueIdConfig{" +
                "targetTenant='" + targetTenant + '\'' +
                ", claimExternalId='" + claimExternalId + '\'' +
                ", claimExtendedExternalId='" + claimExtendedExternalId + '\'' +
                ", secondaryUserstoreDomain='" + secondaryUserstoreDomain + '\'' +
                ", allocatorDatasourceName='" + allocatorDatasourceName + '\'' +
                ", startBaseline=" + startBaseline +
                '}';
    }
}
