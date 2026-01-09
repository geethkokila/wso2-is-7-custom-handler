package com.myuser.uniqueid;

import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;
import org.wso2.carbon.ndatasource.core.CarbonDataSource;
import org.wso2.carbon.ndatasource.core.DataSourceService;

import javax.sql.DataSource;
import java.lang.reflect.Method;

public final class UniqueIDDataSource {

    private UniqueIDDataSource() {}

    public static DataSource lookup(BundleContext ctx, String configuredName) {
        if (configuredName == null || configuredName.trim().isEmpty()) {
            throw new IllegalArgumentException("Datasource name is empty. Set uniqueid.allocatorDatasourceName.");
        }

        DataSourceService svc = getDataSourceService(ctx);

        // 1) Try exactly what user configured
        DataSource ds = tryGet(svc, configuredName.trim());
        if (ds != null) return ds;

        // 2) If "jdbc/NAME", also try "NAME"
        String v = configuredName.trim();
        if (v.regionMatches(true, 0, "jdbc/", 0, 5)) {
            String noJdbc = v.substring(5);
            ds = tryGet(svc, noJdbc);
            if (ds != null) return ds;
        }

        throw new IllegalStateException("Carbon datasource not found. Tried '" + configuredName + "'" +
                (v.regionMatches(true, 0, "jdbc/", 0, 5) ? (" and '" + v.substring(5) + "'") : ""));
    }

    private static DataSourceService getDataSourceService(BundleContext ctx) {
        ServiceReference<?> ref = ctx.getServiceReference(DataSourceService.class.getName());
        if (ref == null) {
            throw new IllegalStateException("DataSourceService OSGi service not available yet.");
        }
        Object svc = ctx.getService(ref);
        if (!(svc instanceof DataSourceService)) {
            throw new IllegalStateException("Failed to obtain DataSourceService from OSGi.");
        }
        return (DataSourceService) svc;
    }

    private static DataSource tryGet(DataSourceService svc, String name) {
        try {
            CarbonDataSource cds = svc.getDataSource(name);
            if (cds == null) return null;

            Object obj = extractUnderlying(cds);
            if (obj instanceof DataSource) return (DataSource) obj;
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static Object extractUnderlying(CarbonDataSource cds) {
        String[] candidates = new String[] { "getDSObject", "getDataSourceObject", "getDataSource", "getDsObject" };
        for (String m : candidates) {
            try {
                Method method = cds.getClass().getMethod(m);
                method.setAccessible(true);
                return method.invoke(cds);
            } catch (Exception ignore) { }
        }
        throw new IllegalStateException("Unable to extract datasource from CarbonDataSource (no known getter).");
    }
}
