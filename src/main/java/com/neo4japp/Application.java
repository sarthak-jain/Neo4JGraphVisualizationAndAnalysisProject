package com.neo4japp;

import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.servlet.DefaultServlet;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;

public class Application {
    private static final String NEO4J_URI = "neo4j://127.0.0.1:7687";
    private static final String NEO4J_USER = "neo4j";
    private static final String NEO4J_PASSWORD = "sarthakjain";
    private static final int PORT = 8080;

    public static void main(String[] args) throws Exception {
        // Initialize Neo4j service
        Neo4jService neo4jService = new Neo4jService(NEO4J_URI, NEO4J_USER, NEO4J_PASSWORD);

        // Test connection
        if (!neo4jService.testConnection()) {
            System.err.println("Failed to connect to Neo4j at " + NEO4J_URI);
            System.err.println("Make sure Neo4j is running and credentials are correct.");
            System.exit(1);
        }
        System.out.println("Connected to Neo4j successfully!");

        // Create Jetty server
        Server server = new Server(PORT);

        // Set up servlet context
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.SESSIONS);
        context.setContextPath("/");

        // Get the webapp directory path
        String webappPath = Application.class.getClassLoader().getResource("webapp").toExternalForm();
        context.setResourceBase(webappPath);

        // Register the Graph API servlet
        context.addServlet(new ServletHolder(new GraphServlet(neo4jService)), "/api/query");

        // Serve static files
        ServletHolder staticHolder = new ServletHolder("default", DefaultServlet.class);
        staticHolder.setInitParameter("dirAllowed", "false");
        context.addServlet(staticHolder, "/");

        server.setHandler(context);

        // Graceful shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                neo4jService.close();
                server.stop();
                System.out.println("Server stopped.");
            } catch (Exception e) {
                e.printStackTrace();
            }
        }));

        // Start server
        server.start();
        System.out.println("Server started at http://localhost:" + PORT);
        System.out.println("Press Ctrl+C to stop.");
        server.join();
    }
}
