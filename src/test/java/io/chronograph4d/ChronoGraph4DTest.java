package io.chronograph4d;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class ChronoGraph4DTest {

    @Test
    void vec3DistanceWorks() {
        ChronoGraph4D.Vec3 a = new ChronoGraph4D.Vec3(0, 0, 0);
        ChronoGraph4D.Vec3 b = new ChronoGraph4D.Vec3(3, 4, 12);
        assertEquals(13.0, a.distance(b), 1e-9);
    }

    @Test
    void vec3LerpWorks() {
        ChronoGraph4D.Vec3 a = new ChronoGraph4D.Vec3(0, 0, 0);
        ChronoGraph4D.Vec3 b = new ChronoGraph4D.Vec3(10, 20, 30);
        ChronoGraph4D.Vec3 mid = ChronoGraph4D.Vec3.lerp(a, b, 0.5);

        assertEquals(5.0, mid.x(), 1e-9);
        assertEquals(10.0, mid.y(), 1e-9);
        assertEquals(15.0, mid.z(), 1e-9);
    }

    @Test
    void vertexPositionAtExactTimeWorks() {
        ChronoGraph4D.Vertex4D v = new ChronoGraph4D().addVertex("A");
        v.setPosition(0, new ChronoGraph4D.Vec3(1, 2, 3));

        assertEquals(new ChronoGraph4D.Vec3(1, 2, 3), v.positionAt(0));
    }

    @Test
    void vertexPositionAtInterpolatedTimeWorks() {
        ChronoGraph4D.Vertex4D v = new ChronoGraph4D().addVertex("A");
        v.setPosition(0, new ChronoGraph4D.Vec3(0, 0, 0));
        v.setPosition(10, new ChronoGraph4D.Vec3(10, 20, 30));

        ChronoGraph4D.Vec3 p = v.positionAt(5);

        assertEquals(5.0, p.x(), 1e-9);
        assertEquals(10.0, p.y(), 1e-9);
        assertEquals(15.0, p.z(), 1e-9);
    }

    @Test
    void vertexPositionAtMissingTimeThrows() {
        ChronoGraph4D.Vertex4D v = new ChronoGraph4D().addVertex("A");
        v.setPosition(10, new ChronoGraph4D.Vec3(1, 2, 3));

        assertThrows(IllegalArgumentException.class, () -> v.positionAt(0));
        assertThrows(IllegalArgumentException.class, () -> v.positionAt(20));
    }

    @Test
    void edgeActiveAtBoundariesWorks() {
        ChronoGraph4D.Edge4D e =
                new ChronoGraph4D.Edge4D("A", "B", 1, 3, false, null);

        assertFalse(e.activeAt(0.999));
        assertTrue(e.activeAt(1));
        assertTrue(e.activeAt(2));
        assertTrue(e.activeAt(3));
        assertFalse(e.activeAt(3.001));
    }

    @Test
    void addEdgeRequiresExistingVertices() {
        ChronoGraph4D g = new ChronoGraph4D();
        g.addVertex("A");

        assertThrows(IllegalArgumentException.class,
                () -> g.addEdge("A", "B", 0, 1, false));
    }

    @Test
    void activeEdgesFiltersByTimeAndVertexExistence() {
        ChronoGraph4D g = squareGraph();

        assertEquals(4, g.activeEdges(5).size());
        assertEquals(0, g.activeEdges(11).size());
    }

    @Test
    void adjacencyAtUndirectedWorks() {
        ChronoGraph4D g = new ChronoGraph4D();
        g.setPosition("A", 0, 0, 0, 0);
        g.setPosition("A", 10, 0, 0, 0);
        g.setPosition("B", 0, 1, 0, 0);
        g.setPosition("B", 10, 1, 0, 0);
        g.addEdge("A", "B", 0, 10, false);

        Map<String, List<String>> adj = g.adjacencyAt(5);

        assertEquals(List.of("B"), adj.get("A"));
        assertEquals(List.of("A"), adj.get("B"));
    }

    @Test
    void adjacencyAtDirectedWorks() {
        ChronoGraph4D g = new ChronoGraph4D();
        g.setPosition("A", 0, 0, 0, 0);
        g.setPosition("A", 10, 0, 0, 0);
        g.setPosition("B", 0, 1, 0, 0);
        g.setPosition("B", 10, 1, 0, 0);
        g.addEdge("A", "B", 0, 10, true);

        Map<String, List<String>> adj = g.adjacencyAt(5);

        assertEquals(List.of("B"), adj.get("A"));
        assertEquals(List.of(), adj.get("B"));
    }

    @Test
    void connectedComponentsAtWorks() {
        ChronoGraph4D g = new ChronoGraph4D();

        g.setPosition("A", 0, 0, 0, 0);
        g.setPosition("A", 10, 0, 0, 0);
        g.setPosition("B", 0, 1, 0, 0);
        g.setPosition("B", 10, 1, 0, 0);
        g.setPosition("C", 0, 10, 0, 0);
        g.setPosition("C", 10, 10, 0, 0);

        g.addEdge("A", "B", 0, 10, false);

        assertEquals(2, g.connectedComponentsAt(5));
    }

    @Test
    void betaOneAtWorksForCycle() {
        ChronoGraph4D g = squareGraph();

        assertEquals(1, g.betaOneAt(5));
    }

    @Test
    void shortestPathAtWorks() {
        ChronoGraph4D g = squareGraph();

        List<String> path = g.shortestPathAt("A", "C", 5);

        assertFalse(path.isEmpty());
        assertEquals("A", path.get(0));
        assertEquals("C", path.get(path.size() - 1));
        assertEquals(3, path.size());
    }

    @Test
    void shortestPathAtReturnsEmptyWhenUnavailable() {
        ChronoGraph4D g = squareGraph();

        assertEquals(List.of(), g.shortestPathAt("A", "Z", 5));
        assertEquals(List.of(), g.shortestPathAt("A", "C", 20));
    }

    @Test
    void totalLengthAtWorks() {
        ChronoGraph4D g = squareGraph();

        assertEquals(4.0, g.totalLengthAt(5), 1e-9);
    }

    private ChronoGraph4D squareGraph() {
        ChronoGraph4D g = new ChronoGraph4D();

        g.setPosition("A", 0, 0, 0, 0);
        g.setPosition("A", 10, 0, 0, 0);

        g.setPosition("B", 0, 1, 0, 0);
        g.setPosition("B", 10, 1, 0, 0);

        g.setPosition("C", 0, 1, 1, 0);
        g.setPosition("C", 10, 1, 1, 0);

        g.setPosition("D", 0, 0, 1, 0);
        g.setPosition("D", 10, 0, 1, 0);

        g.addEdge("A", "B", 0, 10, false);
        g.addEdge("B", "C", 0, 10, false);
        g.addEdge("C", "D", 0, 10, false);
        g.addEdge("D", "A", 0, 10, false);

        return g;
    }

        @Test
    void activeVertexIdsAtReturnsImmutableActiveVertices() {
        ChronoGraph4D g = squareGraph();

        assertEquals(Set.of("A", "B", "C", "D"), g.activeVertexIdsAt(5));
        assertThrows(UnsupportedOperationException.class, () -> g.activeVertexIdsAt(5).add("X"));
    }

    @Test
    void snapshotAtReturnsImmutableSnapshot() {
        ChronoGraph4D g = squareGraph();

        ChronoGraph4D.Snapshot s = g.snapshotAt(5);

        assertEquals(5, s.time(), 1e-9);
        assertEquals(Set.of("A", "B", "C", "D"), s.activeVertexIds());
        assertEquals(4, s.activeEdges().size());
        assertEquals(1, s.beta0());
        assertEquals(1, s.beta1());
        assertEquals(4.0, s.totalLength(), 1e-9);

        assertThrows(UnsupportedOperationException.class, () -> s.activeVertexIds().add("X"));
        assertThrows(UnsupportedOperationException.class, () -> s.activeEdges().clear());
        assertThrows(UnsupportedOperationException.class, () -> s.adjacency().put("X", List.of()));
    }

    @Test
    void degreeAtWorks() {
        ChronoGraph4D g = squareGraph();

        assertEquals(2, g.degreeAt("A", 5));
        assertEquals(0, g.degreeAt("Z", 5));
        assertEquals(0, g.degreeAt("A", 20));
    }

    @Test
    void inDegreeAndOutDegreeWorkForDirectedEdges() {
        ChronoGraph4D g = new ChronoGraph4D();

        g.setPosition("A", 0, 0, 0, 0);
        g.setPosition("A", 10, 0, 0, 0);
        g.setPosition("B", 0, 1, 0, 0);
        g.setPosition("B", 10, 1, 0, 0);
        g.setPosition("C", 0, 2, 0, 0);
        g.setPosition("C", 10, 2, 0, 0);

        g.addEdge("A", "B", 0, 10, true);
        g.addEdge("C", "B", 0, 10, true);

        assertEquals(0, g.inDegreeAt("A", 5));
        assertEquals(1, g.outDegreeAt("A", 5));
        assertEquals(2, g.inDegreeAt("B", 5));
        assertEquals(0, g.outDegreeAt("B", 5));
    }

    @Test
    void inDegreeAndOutDegreeCountUndirectedEdgesBothWays() {
        ChronoGraph4D g = squareGraph();

        assertEquals(2, g.inDegreeAt("A", 5));
        assertEquals(2, g.outDegreeAt("A", 5));
    }

    @Test
    void pathLengthAtWorks() {
        ChronoGraph4D g = squareGraph();

        assertEquals(2.0, g.pathLengthAt(List.of("A", "B", "C"), 5), 1e-9);
        assertEquals(0.0, g.pathLengthAt(List.of("A"), 5), 1e-9);
    }

    @Test
    void pathLengthAtThrowsForInvalidPath() {
        ChronoGraph4D g = squareGraph();

        assertThrows(IllegalArgumentException.class,
                () -> g.pathLengthAt(List.of("A", "C"), 5));
    }

    @Test
    void shortestWeightedPathAtWorksForUndirectedGraph() {
        ChronoGraph4D g = squareGraph();

        List<String> path = g.shortestWeightedPathAt("A", "C", 5);

        assertFalse(path.isEmpty());
        assertEquals("A", path.get(0));
        assertEquals("C", path.get(path.size() - 1));
        assertEquals(2.0, g.pathLengthAt(path, 5), 1e-9);
    }

    @Test
    void shortestWeightedPathAtRespectsDirectedEdges() {
        ChronoGraph4D g = new ChronoGraph4D();

        g.setPosition("A", 0, 0, 0, 0);
        g.setPosition("A", 10, 0, 0, 0);
        g.setPosition("B", 0, 1, 0, 0);
        g.setPosition("B", 10, 1, 0, 0);

        g.addEdge("A", "B", 0, 10, true);

        assertEquals(List.of("A", "B"), g.shortestWeightedPathAt("A", "B", 5));
        assertEquals(List.of(), g.shortestWeightedPathAt("B", "A", 5));
    }

    @Test
    void shortestWeightedPathAtReturnsEmptyWhenUnavailable() {
        ChronoGraph4D g = squareGraph();

        assertEquals(List.of(), g.shortestWeightedPathAt("A", "Z", 5));
        assertEquals(List.of(), g.shortestWeightedPathAt("A", "C", 20));
    }

    @Test
    void testJsonRoundTrip() {

    ChronoGraph4D original = squareGraph();

    String json = original.toJson();

    ChronoGraph4D restored =
            ChronoGraph4D.fromJson(json);

    assertEquals(
            original.activeEdges(5).size(),
            restored.activeEdges(5).size()
    );

    assertEquals(
            original.betaOneAt(5),
            restored.betaOneAt(5)
    );

    assertEquals(
            original.totalLengthAt(5),
            restored.totalLengthAt(5),
            1e-9
    );
}

    @Test
    void testSaveLoadRoundTrip() throws Exception {
    ChronoGraph4D original = squareGraph();

    Path temp = Files.createTempFile("chronograph4d-", ".json");

    original.save(temp);
    ChronoGraph4D restored = ChronoGraph4D.load(temp);

    assertEquals(original.betaOneAt(5), restored.betaOneAt(5));
    assertEquals(original.totalLengthAt(5), restored.totalLengthAt(5), 1e-9);

    Files.deleteIfExists(temp);
}



    @Test
    void testSnapshotCsvExport() throws Exception {

    ChronoGraph4D graph = squareGraph();

    Path file =
            Files.createTempFile("snapshot", ".csv");

    graph.exportSnapshotCsv(5, file);

    String csv =
            Files.readString(file);

    assertTrue(csv.contains("vertex_id"));
    assertTrue(csv.contains("edge_from"));
    assertTrue(csv.contains("A"));
    assertTrue(csv.contains("B"));

    Files.deleteIfExists(file);
}

    @Test
    void testMalformedJsonThrows() {

    assertThrows(
            IllegalArgumentException.class,
            () -> ChronoGraph4D.fromJson("{broken")
    );
}

    @Test
    void testMissingFileThrows() {

    Path path =
            Path.of("does-not-exist.json");

    assertThrows(
            IOException.class,
            () -> ChronoGraph4D.load(path)
    );
}

}