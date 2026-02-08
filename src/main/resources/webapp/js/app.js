// Graph visualization instance
let network = null;
let nodesDataSet = null;
let edgesDataSet = null;

// Color palette for different node types
const nodeColors = {
    'Movie': { background: '#e94560', border: '#ff6b6b' },
    'Person': { background: '#4ade80', border: '#86efac' },
    'Genre': { background: '#60a5fa', border: '#93c5fd' },
    'User': { background: '#fbbf24', border: '#fcd34d' },
    'default': { background: '#a78bfa', border: '#c4b5fd' }
};

// Debug helper
function debug(message) {
    console.log(message);
    const debugOutput = document.getElementById('debugOutput');
    if (debugOutput) {
        debugOutput.textContent += '\n' + message;
        debugOutput.scrollTop = debugOutput.scrollHeight;
    }
}

// Initialize the application
document.addEventListener('DOMContentLoaded', () => {
    debug('DOM loaded, initializing...');
    try {
        initGraph();
        debug('Graph initialized');
    } catch (e) {
        debug('ERROR initializing graph: ' + e.message);
    }
    loadSampleQueries();
});

// Initialize the Vis.js graph
function initGraph() {
    debug('initGraph starting...');
    const container = document.getElementById('graph');
    debug('Container found: ' + (container ? 'yes' : 'no'));
    debug('Container dimensions: ' + container.offsetWidth + 'x' + container.offsetHeight);

    // Check if vis is loaded
    debug('vis library loaded: ' + (typeof vis !== 'undefined'));
    if (typeof vis === 'undefined') {
        debug('ERROR: vis library not loaded!');
        return;
    }

    nodesDataSet = new vis.DataSet([]);
    edgesDataSet = new vis.DataSet([]);
    debug('DataSets created');

    const data = {
        nodes: nodesDataSet,
        edges: edgesDataSet
    };

    const options = {
        nodes: {
            shape: 'dot',
            size: 20,
            font: {
                size: 14,
                color: '#ffffff'
            },
            borderWidth: 2,
            shadow: true
        },
        edges: {
            width: 2,
            color: { color: '#555', highlight: '#e94560' },
            font: {
                size: 11,
                color: '#888',
                strokeWidth: 0
            },
            arrows: {
                to: { enabled: true, scaleFactor: 0.5 }
            },
            smooth: {
                type: 'continuous'
            }
        },
        physics: {
            forceAtlas2Based: {
                gravitationalConstant: -50,
                centralGravity: 0.01,
                springLength: 100,
                springConstant: 0.08
            },
            maxVelocity: 50,
            solver: 'forceAtlas2Based',
            timestep: 0.35,
            stabilization: {
                iterations: 150
            }
        },
        interaction: {
            hover: true,
            tooltipDelay: 200
        }
    };

    network = new vis.Network(container, data, options);
    debug('Network created: ' + (network ? 'yes' : 'no'));

    // Handle node click to show details
    network.on('click', (params) => {
        if (params.nodes.length > 0) {
            const nodeId = params.nodes[0];
            const node = nodesDataSet.get(nodeId);
            showNodeDetails(node);
        } else {
            hideNodeDetails();
        }
    });
}

// Execute the Cypher query
async function executeQuery() {
    debug('=== executeQuery called ===');
    const queryInput = document.getElementById('queryInput');
    const executeBtn = document.getElementById('executeBtn');

    const query = queryInput.value.trim();
    debug('Query: ' + query);

    if (!query) {
        setStatus('Please enter a query', 'error');
        return;
    }

    executeBtn.disabled = true;
    setStatus('Executing query...', '');

    try {
        debug('Sending POST to /api/query');
        const requestBody = JSON.stringify({ query });

        const response = await fetch('/api/query', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: requestBody
        });

        debug('Response status: ' + response.status);

        const responseText = await response.text();
        debug('Response length: ' + responseText.length + ' chars');

        let data;
        try {
            data = JSON.parse(responseText);
            debug('JSON parsed successfully');
        } catch (parseError) {
            debug('JSON parse ERROR: ' + parseError.message);
            setStatus('Error: Invalid JSON response', 'error');
            return;
        }

        if (data.error) {
            debug('Server error: ' + data.error);
            setStatus('Error: ' + data.error, 'error');
            return;
        }

        debug('Nodes: ' + (data.nodes?.length || 0) + ', Edges: ' + (data.edges?.length || 0));

        // Show first node as sample
        if (data.nodes && data.nodes.length > 0) {
            debug('First node: ' + JSON.stringify(data.nodes[0]).substring(0, 200));
        }

        updateGraph(data);
        setStatus(`Found ${data.nodes.length} nodes and ${data.edges.length} relationships`, 'success');

    } catch (error) {
        debug('Fetch ERROR: ' + error.message);
        setStatus('Error: ' + error.message, 'error');
    } finally {
        executeBtn.disabled = false;
    }
}

// Update the graph with new data
function updateGraph(data) {
    debug('=== updateGraph called ===');

    try {
        // Check if network exists
        if (!network) {
            debug('ERROR: network is null/undefined!');
            return;
        }
        debug('Network exists: ' + (network ? 'yes' : 'no'));

        // Check container dimensions
        const container = document.getElementById('graph');
        debug('Container size: ' + container.offsetWidth + 'x' + container.offsetHeight);

        // Clear existing data
        nodesDataSet.clear();
        edgesDataSet.clear();
        debug('Cleared existing data');

        // Process nodes
        const nodes = data.nodes.map(node => {
            const colors = nodeColors[node.group] || nodeColors.default;
            return {
                id: node.id,
                label: node.label || 'Unknown',
                group: node.group || 'default',
                color: colors,
                title: `${node.group || 'Node'}: ${node.label || node.id}`,
                properties: node.properties
            };
        });
        debug('Processed ' + nodes.length + ' nodes');

        // Process edges
        const edges = data.edges.map(edge => ({
            id: edge.id,
            from: edge.from,
            to: edge.to,
            label: edge.label
        }));
        debug('Processed ' + edges.length + ' edges');

        nodesDataSet.add(nodes);
        debug('Added nodes to dataset, count: ' + nodesDataSet.length);

        edgesDataSet.add(edges);
        debug('Added edges to dataset, count: ' + edgesDataSet.length);

        // Update legend
        updateLegend(data.nodes);

        // Fit the graph to view
        setTimeout(() => {
            network.fit({ animation: true });
            debug('Graph fitted to view');
        }, 100);

        debug('updateGraph completed successfully');

    } catch (e) {
        debug('ERROR in updateGraph: ' + e.message);
        console.error('updateGraph error:', e);
    }
}

// Update the legend with node types
function updateLegend(nodes) {
    const groups = [...new Set(nodes.map(n => n.group))];
    const legendItems = document.getElementById('legendItems');

    legendItems.innerHTML = groups.map(group => {
        const colors = nodeColors[group] || nodeColors.default;
        return `
            <div class="legend-item">
                <div class="legend-color" style="background: ${colors.background}"></div>
                <span>${group}</span>
            </div>
        `;
    }).join('');
}

// Load sample queries from the server
async function loadSampleQueries() {
    try {
        const response = await fetch('/api/query');
        const queries = await response.json();

        const container = document.getElementById('sampleQueriesList');
        container.innerHTML = queries.map(q => `
            <div class="sample-query" onclick="setQuery('${escapeHtml(q.query)}')">
                ${q.name}
            </div>
        `).join('');
    } catch (error) {
        console.error('Failed to load sample queries:', error);
    }
}

// Set a query in the input field
function setQuery(query) {
    document.getElementById('queryInput').value = query;
}

// Show node details in the sidebar
function showNodeDetails(node) {
    const nodeInfo = document.getElementById('nodeInfo');
    const nodeDetails = document.getElementById('nodeDetails');

    nodeInfo.style.display = 'block';
    nodeDetails.textContent = JSON.stringify(node.properties || {}, null, 2);
}

// Hide node details
function hideNodeDetails() {
    document.getElementById('nodeInfo').style.display = 'none';
}

// Set status bar message
function setStatus(message, type) {
    const statusBar = document.getElementById('statusBar');
    statusBar.textContent = message;
    statusBar.className = 'status-bar ' + type;
}

// Escape HTML for safe display
function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML.replace(/'/g, "\\'");
}

// Handle Enter key in query input
document.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && e.ctrlKey) {
        executeQuery();
    }
});
