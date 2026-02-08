package com.neo4japp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.*;

public class GraphServlet extends HttpServlet {
    private final Neo4jService neo4jService;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public GraphServlet(Neo4jService neo4jService) {
        this.neo4jService = neo4jService;
        logMsg("GraphServlet initialized");
    }

    private void logMsg(String message) {
        System.out.println("[GraphServlet] " + java.time.LocalTime.now() + " " + message);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        logMsg("=== POST /api/query received ===");
        logMsg("Content-Type: " + req.getContentType());
        logMsg("Content-Length: " + req.getContentLength());

        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        resp.setHeader("Access-Control-Allow-Origin", "*");

        try {
            // Read request body
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = req.getReader()) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }
            String requestBodyStr = sb.toString();
            logMsg("Request body: " + requestBodyStr);

            JsonObject requestBody = gson.fromJson(requestBodyStr, JsonObject.class);
            if (requestBody == null || !requestBody.has("query")) {
                logMsg("ERROR: No 'query' field in request body");
                resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                resp.getWriter().write("{\"error\": \"Missing 'query' field\"}");
                return;
            }

            String query = requestBody.get("query").getAsString();
            logMsg("Executing Cypher query: " + query);

            // Execute the query
            long startTime = System.currentTimeMillis();
            Map<String, Object> result = neo4jService.executeQuery(query);
            long duration = System.currentTimeMillis() - startTime;

            logMsg("Query executed in " + duration + "ms");
            logMsg("Result - nodes: " + ((List<?>)result.get("nodes")).size() + ", edges: " + ((List<?>)result.get("edges")).size());

            String jsonResult = gson.toJson(result);
            logMsg("Response JSON length: " + jsonResult.length() + " chars");

            resp.setStatus(HttpServletResponse.SC_OK);
            resp.getWriter().write(jsonResult);
            logMsg("Response sent successfully");

        } catch (Exception e) {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            logMsg("ERROR: " + e.getMessage());
            logMsg("Stack trace: " + sw.toString());

            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            resp.getWriter().write(gson.toJson(error));
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        logMsg("=== GET /api/query received (sample queries) ===");
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        resp.setHeader("Access-Control-Allow-Origin", "*");

        // Return sample queries
        List<Map<String, String>> sampleQueries = new ArrayList<>();

        sampleQueries.add(createQuery("All Movies (limit 25)",
                "MATCH (m:Movie) RETURN m LIMIT 25"));

        sampleQueries.add(createQuery("Movies with Actors",
                "MATCH (m:Movie)<-[:ACTED_IN]-(a:Person) RETURN m, a LIMIT 50"));

        sampleQueries.add(createQuery("Movie Genres",
                "MATCH (m:Movie)-[:IN_GENRE]->(g:Genre) RETURN m, g LIMIT 50"));

        sampleQueries.add(createQuery("Directors and Movies",
                "MATCH (d:Person)-[:DIRECTED]->(m:Movie) RETURN d, m LIMIT 50"));

        sampleQueries.add(createQuery("Actor Collaborations",
                "MATCH (a:Person)-[:ACTED_IN]->(m:Movie)<-[:ACTED_IN]-(b:Person) WHERE a <> b RETURN a, m, b LIMIT 50"));

        sampleQueries.add(createQuery("Highly Rated Movies",
                "MATCH (m:Movie) WHERE m.imdbRating > 8.0 RETURN m LIMIT 25"));

        resp.getWriter().write(gson.toJson(sampleQueries));
    }

    private Map<String, String> createQuery(String name, String query) {
        Map<String, String> q = new HashMap<>();
        q.put("name", name);
        q.put("query", query);
        return q;
    }
}
