package com.dlocal.simulator;

import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

public final class SimulatorApplication {
    private static final Logger LOG = LoggerFactory.getLogger(SimulatorApplication.class);

    private SimulatorApplication() {
    }

    public static void main(String[] args) throws Exception {
        int port = resolvePort();
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.register(SimulatorWebConfig.class);

        DispatcherServlet dispatcher = new DispatcherServlet(context);
        ServletContextHandler handler = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        handler.setContextPath("/");
        handler.addServlet(new ServletHolder("dispatcher", dispatcher), "/*");

        Server server = new Server(port);
        server.setHandler(handler);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("Stopping Simulator dashboard...");
            try {
                server.stop();
            } catch (Exception ex) {
                LOG.warn("Error stopping Jetty", ex);
            }
            context.close();
        }));

        server.start();
        LOG.info("Simulator dashboard running at http://localhost:{}", port);
        server.join();
    }

    private static int resolvePort() {
        String envPort = System.getenv("SERVER_PORT");
        if (envPort != null && !envPort.trim().isEmpty()) {
            return Integer.parseInt(envPort.trim());
        }
        return Integer.parseInt(System.getProperty("server.port", "8090"));
    }
}
