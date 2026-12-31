package com.dlocal.pm.infrastructure.bootstrap;

import com.dlocal.pm.infrastructure.config.PaymentAppConfig;
import com.dlocal.pm.infrastructure.config.PaymentWebConfig;
import com.dlocal.pm.infrastructure.config.SchedulerConfig;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

public final class PaymentManagerApplication {
    private static final Logger LOG = LoggerFactory.getLogger(PaymentManagerApplication.class);

    private PaymentManagerApplication() {
    }

    public static void main(String[] args) throws Exception {
        int port = resolvePort();
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.register(PaymentAppConfig.class, PaymentWebConfig.class, SchedulerConfig.class);

        DispatcherServlet dispatcherServlet = new DispatcherServlet(context);
        ServletContextHandler handler = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        handler.setContextPath("/");
        handler.addServlet(new ServletHolder("dispatcher", dispatcherServlet), "/*");

        Server server = new Server(port);
        server.setHandler(handler);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("Stopping Payment Manager service...");
            try {
                server.stop();
            } catch (Exception ex) {
                LOG.warn("Error stopping Jetty server", ex);
            }
            context.close();
        }));

        server.start();
        LOG.info("Payment Manager service listening on port {}", port);
        server.join();
    }

    private static int resolvePort() {
        String envPort = System.getenv("SERVER_PORT");
        if (envPort != null && !envPort.trim().isEmpty()) {
            return Integer.parseInt(envPort.trim());
        }
        return Integer.parseInt(System.getProperty("server.port", "8080"));
    }
}
