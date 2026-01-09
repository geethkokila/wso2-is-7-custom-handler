package com.myuser.uniqueid;

import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceRegistration;
import org.osgi.util.tracker.ServiceTracker;
import org.wso2.carbon.identity.event.handler.AbstractEventHandler;
import org.wso2.carbon.ndatasource.core.DataSourceService;

import java.util.Hashtable;

public class Activator implements BundleActivator {

    private ServiceTracker<DataSourceService, DataSourceService> dsTracker;
    private ServiceRegistration<?> handlerReg;

    @Override
    public void start(BundleContext context) {

        System.out.println("### UniqueID Activator START: waiting for DataSourceService ###");

        // Track DataSourceService; register handler when it becomes available
        dsTracker = new ServiceTracker<DataSourceService, DataSourceService>(
                context, DataSourceService.class, null) {

            @Override
            public DataSourceService addingService(org.osgi.framework.ServiceReference<DataSourceService> reference) {

                DataSourceService svc = super.addingService(reference);

                // Register handler only once
                if (handlerReg != null) {
                    return svc;
                }

                try {
                    UniqueIDSelfSignupHandler handler = new UniqueIDSelfSignupHandler();
                    handler.init(context); // will now succeed because DS service exists

                    Hashtable<String, Object> props = new Hashtable<>();
                    handlerReg = context.registerService(
                            AbstractEventHandler.class.getName(), handler, props);

                    System.out.println("### UniqueID Handler REGISTERED after DataSourceService became available ###");
                } catch (Exception e) {
                    System.err.println("### UniqueID Handler registration FAILED ### " + e.getMessage());
                    e.printStackTrace();
                }

                return svc;
            }
        };

        dsTracker.open();
    }

    @Override
    public void stop(BundleContext context) {

        if (handlerReg != null) {
            try { handlerReg.unregister(); } catch (Exception ignore) {}
            handlerReg = null;
        }

        if (dsTracker != null) {
            try { dsTracker.close(); } catch (Exception ignore) {}
            dsTracker = null;
        }

        System.out.println("### UniqueID Activator STOPPED ###");
    }
}
