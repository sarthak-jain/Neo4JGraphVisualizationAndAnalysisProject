# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Java web application that connects to Neo4j graph database and displays query results using Vis.js graph visualization.

## Build and Run

```bash
# Build and run (requires Maven)
mvn clean compile exec:java

# Application runs at http://localhost:8080
```

**Requirements:**
- Java 21+
- Maven 3.x
- Neo4j database running at `neo4j://127.0.0.1:7687`

## Architecture

```
src/main/java/com/neo4japp/
├── Application.java      # Main entry point, starts embedded Jetty server
├── Neo4jService.java     # Neo4j driver wrapper, executes Cypher queries
└── GraphServlet.java     # REST API: POST /api/query, GET /api/query (samples)

src/main/resources/webapp/
├── index.html            # Main UI page
└── js/app.js             # Frontend logic, Vis.js graph rendering
```

## Key Components

- **Neo4jService**: Converts Neo4j query results (nodes, relationships, paths) to Vis.js-compatible JSON format
- **GraphServlet**: REST endpoint that accepts Cypher queries and returns `{nodes: [...], edges: [...]}`
- **Frontend**: Dark-themed UI with query input, sample queries, and interactive graph visualization

## API

**POST /api/query**
```json
Request:  { "query": "MATCH (m:Movie) RETURN m LIMIT 10" }
Response: { "nodes": [...], "edges": [...] }
```

**GET /api/query** - Returns list of sample queries

## Neo4j Connection

Configured in `Application.java`:
- URI: `neo4j://127.0.0.1:7687`
- User: `neo4j`
