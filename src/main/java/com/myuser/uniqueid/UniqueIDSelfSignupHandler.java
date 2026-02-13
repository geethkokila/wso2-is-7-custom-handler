package com.myuser.uniqueid;

import org.osgi.framework.BundleContext;
import org.wso2.carbon.identity.event.IdentityEventConstants;
import org.wso2.carbon.identity.event.IdentityEventException;
import org.wso2.carbon.identity.event.event.Event;
import org.wso2.carbon.identity.event.handler.AbstractEventHandler;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.Map;

public class UniqueIDSelfSignupHandler extends AbstractEventHandler {

    private volatile UniqueIDAllocator allocator;

    public void init(BundleContext ctx) {
        UniqueIdConfig cfg = UniqueIdConfig.get();
        System.out.println("### UniqueID allocator datasource (from properties) = " + cfg.getAllocatorDatasourceName());

        DataSource ds = UniqueIDDataSource.lookup(ctx, cfg.getAllocatorDatasourceName());
        allocator = new UniqueIDAllocator(ds);

        System.out.println("### UniqueIDSelfSignupHandler INIT OK ### " + cfg);
    }

    @Override
    public String getName() {
        return "UniqueIDSelfSignupHandler";
    }

    @Override
    public void handleEvent(Event event) throws IdentityEventException {

        if (!UniqueIdConfig.EVT_POST_ADD_USER.equals(event.getEventName())) {
            return;
        }

        System.out.println("### UniqueID EVENT RECEIVED: " + event.getEventName() + " ###");

        UniqueIdConfig cfg = UniqueIdConfig.get();
        Map<String, Object> props = event.getEventProperties();

        String userName = (String) props.get(IdentityEventConstants.EventProperty.USER_NAME);
        String tenantDomain = (String) props.get(IdentityEventConstants.EventProperty.TENANT_DOMAIN);

        if (allocator == null) {
            System.err.println("### UniqueID allocator is NULL (init not executed?) ###");
            return;
        }

        if (userName == null || userName.trim().isEmpty() ||
                tenantDomain == null || tenantDomain.trim().isEmpty()) {
            System.out.println("### UniqueID skip: missing USER_NAME/TENANT_DOMAIN ###");
            return;
        }

        if (!cfg.getTargetTenant().equalsIgnoreCase(tenantDomain)) {
            System.out.println("### UniqueID skip: tenant=" + tenantDomain + " target=" + cfg.getTargetTenant() + " ###");
            return;
        }

        Object usmObj = props.get(IdentityEventConstants.EventProperty.USER_STORE_MANAGER);
        if (!(usmObj instanceof org.wso2.carbon.user.api.UserStoreManager)) {
            System.out.println("### UniqueID skip: USER_STORE_MANAGER missing/wrong type ###");
            return;
        }

        org.wso2.carbon.user.api.UserStoreManager apiUSM =
                (org.wso2.carbon.user.api.UserStoreManager) usmObj;

        if (!(apiUSM instanceof org.wso2.carbon.user.core.UserStoreManager)) {
            throw new IdentityEventException("USER_STORE_MANAGER is not core UserStoreManager; cannot write claims.");
        }

        org.wso2.carbon.user.core.UserStoreManager coreUSM =
                (org.wso2.carbon.user.core.UserStoreManager) apiUSM;

        String createdDomain = null;
        try {
            createdDomain = coreUSM.getRealmConfiguration().getUserStoreProperty("DomainName");
        } catch (Exception ignore) {}

        if ((createdDomain == null || createdDomain.trim().isEmpty()) && userName.contains("/")) {
            createdDomain = userName.substring(0, userName.indexOf('/'));
        }

        if (createdDomain == null ||
                !cfg.getSecondaryUserstoreDomain().equalsIgnoreCase(createdDomain)) {
            System.out.println("### UniqueID skip: createdDomain=" + createdDomain +
                    " targetSecondary=" + cfg.getSecondaryUserstoreDomain() + " ###");
            return;
        }

        try {
            String existing = coreUSM.getUserClaimValue(userName, cfg.getClaimExternalId(), null);
            if (existing == null || existing.trim().isEmpty()) {
                existing = coreUSM.getUserClaimValue(userName, cfg.getClaimExtendedExternalId(), null);
            }
            if (existing != null && !existing.trim().isEmpty()) {
                System.out.println("### UniqueID skip: already set value=" + existing + " ###");
                return;
            }

            long uniqueId = allocator.nextId(tenantDomain, userName);
            String value = String.valueOf(uniqueId);

            coreUSM.setUserClaimValue(userName, cfg.getClaimExternalId(), value, null);
            coreUSM.setUserClaimValue(userName, cfg.getClaimExtendedExternalId(), value, null);

            System.out.println("### UniqueID ASSIGNED value=" + value +
                    " user=" + userName + " tenant=" + tenantDomain +
                    " domain=" + createdDomain + " ###");

        } catch (SQLException e) {
            System.err.println("### UniqueID DB ERROR ### " + e.getMessage());
            e.printStackTrace();
            throw new IdentityEventException("DB error allocating UniqueID.", e);
        } catch (Exception e) {
            System.err.println("### UniqueID ERROR ### " + e.getMessage());
            e.printStackTrace();
            throw new IdentityEventException("Error assigning UniqueID.", e);
        }
    }
}
