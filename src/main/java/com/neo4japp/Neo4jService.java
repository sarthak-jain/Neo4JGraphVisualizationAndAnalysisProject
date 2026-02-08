package com.neo4japp;

import org.neo4j.driver.*;
import org.neo4j.driver.Record;
import org.neo4j.driver.types.Node;
import org.neo4j.driver.types.Path;
import org.neo4j.driver.types.Relationship;
import org.neo4j.driver.types.TypeSystem;

import java.util.*;

public class Neo4jService implements AutoCloseable {
    private final Driver driver;

    public Neo4jService(String uri, String username, String password) {
        log("Initializing Neo4jService with URI: " + uri);
        this.driver = GraphDatabase.driver(uri, AuthTokens.basic(username, password));
        log("Neo4j driver created");
    }

    private void log(String message) {
        System.out.println("[Neo4jService] " + java.time.LocalTime.now() + " " + message);
    }

    public Map<String, Object> executeQuery(String cypher) {
        log("executeQuery called with: " + cypher);
        Set<Map<String, Object>> nodes = new LinkedHashSet<>();
        Set<Map<String, Object>> edges = new LinkedHashSet<>();

        try (Session session = driver.session()) {
            log("Session opened");
            Result result = session.run(cypher);
            log("Query executed, processing results...");

            int recordCount = 0;
            while (result.hasNext()) {
                Record record = result.next();
                recordCount++;
                log("Processing record #" + recordCount + " with " + record.size() + " values");
                for (Value value : record.values()) {
                    log("  Value type: " + value.type().name());
                    processValue(value, nodes, edges);
                }
            }
            log("Processed " + recordCount + " records total");
        } catch (Exception e) {
            log("ERROR in executeQuery: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }

        log("Final result - nodes: " + nodes.size() + ", edges: " + edges.size());
        Map<String, Object> graphData = new HashMap<>();
        graphData.put("nodes", new ArrayList<>(nodes));
        graphData.put("edges", new ArrayList<>(edges));
        return graphData;
    }

    private void processValue(Value value, Set<Map<String, Object>> nodes, Set<Map<String, Object>> edges) {
        String typeName = value.type().name();
        if (value.hasType(TypeSystem.getDefault().NODE())) {
            log("    Processing NODE");
            Map<String, Object> nodeMap = nodeToMap(value.asNode());
            nodes.add(nodeMap);
            log("    Added node: " + nodeMap.get("label"));
        } else if (value.hasType(TypeSystem.getDefault().RELATIONSHIP())) {
            log("    Processing RELATIONSHIP");
            Relationship rel = value.asRelationship();
            edges.add(relationshipToMap(rel));
        } else if (value.hasType(TypeSystem.getDefault().PATH())) {
            log("    Processing PATH");
            Path path = value.asPath();
            for (Node node : path.nodes()) {
                nodes.add(nodeToMap(node));
            }
            for (Relationship rel : path.relationships()) {
                edges.add(relationshipToMap(rel));
            }
        } else if (value.hasType(TypeSystem.getDefault().LIST())) {
            log("    Processing LIST with " + value.size() + " items");
            for (Value item : value.values()) {
                processValue(item, nodes, edges);
            }
        } else if (value.hasType(TypeSystem.getDefault().MAP())) {
            log("    Processing MAP");
            for (Value item : value.values()) {
                processValue(item, nodes, edges);
            }
        } else {
            log("    Skipping value of type: " + typeName);
        }
    }

    private Map<String, Object> nodeToMap(Node node) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", String.valueOf(node.id()));

        // Get the label for display and grouping
        String label = node.labels().iterator().hasNext() ? node.labels().iterator().next() : "Node";
        map.put("group", label);

        // Get a display label from node properties
        String displayLabel = getDisplayLabel(node, label);
        map.put("label", displayLabel);

        // Include all properties
        Map<String, Object> properties = new HashMap<>(node.asMap());
        map.put("properties", properties);

        return map;
    }

    private String getDisplayLabel(Node node, String nodeType) {
        Map<String, Object> props = node.asMap();

        // Try common label properties
        if (props.containsKey("title")) {
            return String.valueOf(props.get("title"));
        }
        if (props.containsKey("name")) {
            return String.valueOf(props.get("name"));
        }
        if (props.containsKey("label")) {
            return String.valueOf(props.get("label"));
        }

        // Fallback to node type with ID
        return nodeType + " " + node.id();
    }

    private Map<String, Object> relationshipToMap(Relationship rel) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", String.valueOf(rel.id()));
        map.put("from", String.valueOf(rel.startNodeId()));
        map.put("to", String.valueOf(rel.endNodeId()));
        map.put("label", rel.type());
        map.put("arrows", "to");
        return map;
    }

    public boolean testConnection() {
        try (Session session = driver.session()) {
            session.run("RETURN 1").consume();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void close() {
        driver.close();
    }
}
