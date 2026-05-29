package io.chronograph4d;

import java.util.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;



/**
 * ChronoGraph4D: a dynamic embedded graph.
 * Formal model: G4 = (V, T, E(t), Phi, A)
 * Vertices have 3D trajectories through time; edges have temporal lifetimes.
 */
public final class ChronoGraph4D {

    private static final ObjectMapper JSON = new ObjectMapper();

    public record Vec3(double x, double y, double z) {
        public double distance(Vec3 o) {
            double dx = x - o.x, dy = y - o.y, dz = z - o.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        public static Vec3 lerp(Vec3 a, Vec3 b, double alpha) {
            return new Vec3(a.x + alpha * (b.x - a.x), a.y + alpha * (b.y - a.y), a.z + alpha * (b.z - a.z));
        }
    }

    public static final class Vertex4D {
        private final String id;
        private final NavigableMap<Double, Vec3> trajectory = new TreeMap<>();
        private final Map<String, Object> attributes = new HashMap<>();
        private Vertex4D(String id) { this.id = Objects.requireNonNull(id); }
        public String id() { return id; }
        public Map<String, Object> attributes() { return attributes; }
        public void setPosition(double t, Vec3 p) { trajectory.put(t, Objects.requireNonNull(p)); }
        public boolean existsAt(double t) { return !trajectory.isEmpty() && t >= trajectory.firstKey() && t <= trajectory.lastKey(); }
        public Vec3 positionAt(double t) {
            if (trajectory.containsKey(t)) return trajectory.get(t);
            var lo = trajectory.floorEntry(t); var hi = trajectory.ceilingEntry(t);
            if (lo == null || hi == null) throw new IllegalArgumentException("No trajectory for " + id + " at t=" + t);
            if (lo.getKey().equals(hi.getKey())) return lo.getValue();
            double a = (t - lo.getKey()) / (hi.getKey() - lo.getKey());
            return Vec3.lerp(lo.getValue(), hi.getValue(), a);
        }
    }

    public record Edge4D(String from, String to, double tStart, double tEnd, boolean directed, Map<String,Object> attributes) {
        public Edge4D {
            Objects.requireNonNull(from); Objects.requireNonNull(to);
            if (tEnd < tStart) throw new IllegalArgumentException("tEnd must be >= tStart");
            attributes = attributes == null ? new HashMap<>() : attributes;
        }
        public boolean activeAt(double t) { return t >= tStart && t <= tEnd; }
    }

    private final Map<String, Vertex4D> vertices = new LinkedHashMap<>();
    private final List<Edge4D> edges = new ArrayList<>();

    public Vertex4D addVertex(String id) { return vertices.computeIfAbsent(id, Vertex4D::new); }
    public void setPosition(String id, double t, double x, double y, double z) { addVertex(id).setPosition(t, new Vec3(x,y,z)); }
    public Edge4D addEdge(String from, String to, double tStart, double tEnd, boolean directed) {
        if (!vertices.containsKey(from) || !vertices.containsKey(to)) throw new IllegalArgumentException("Both vertices must exist");
        Edge4D e = new Edge4D(from, to, tStart, tEnd, directed, new HashMap<>());
        edges.add(e); return e;
    }
    public Collection<Vertex4D> vertices() { return Collections.unmodifiableCollection(vertices.values()); }
    public List<Edge4D> edges() { return Collections.unmodifiableList(edges); }
    public List<Edge4D> activeEdges(double t) {
        List<Edge4D> out = new ArrayList<>();
        for (Edge4D e: edges) if (e.activeAt(t) && vertices.get(e.from).existsAt(t) && vertices.get(e.to).existsAt(t)) out.add(e);
        return out;
    }
    public Map<String, List<String>> adjacencyAt(double t) {
        Map<String, List<String>> adj = new LinkedHashMap<>();
        for (var v: vertices.values()) if (v.existsAt(t)) adj.put(v.id(), new ArrayList<>());
        for (Edge4D e: activeEdges(t)) { adj.get(e.from()).add(e.to()); if (!e.directed()) adj.get(e.to()).add(e.from()); }
        return adj;
    }
    public double edgeLengthAt(Edge4D e, double t) { return vertices.get(e.from()).positionAt(t).distance(vertices.get(e.to()).positionAt(t)); }
    public double totalLengthAt(double t) { double s=0; for (Edge4D e: activeEdges(t)) s += edgeLengthAt(e,t); return s; }
    public int connectedComponentsAt(double t) {
        Map<String,List<String>> adj = adjacencyAt(t); Set<String> seen = new HashSet<>(); int c=0;
        for (String v: adj.keySet()) if (seen.add(v)) { c++; ArrayDeque<String> q = new ArrayDeque<>(); q.add(v); while(!q.isEmpty()) for(String n: adj.get(q.remove())) if(seen.add(n)) q.add(n); }
        return c;
    }
    public int betaOneAt(double t) { return activeEdges(t).size() - adjacencyAt(t).size() + connectedComponentsAt(t); }
    public List<String> shortestPathAt(String start, String goal, double t) {
        Map<String,List<String>> adj = adjacencyAt(t); if(!adj.containsKey(start)||!adj.containsKey(goal)) return List.of();
        Map<String,String> parent = new HashMap<>(); ArrayDeque<String> q = new ArrayDeque<>(); q.add(start); parent.put(start,null);
        while(!q.isEmpty()) { String v=q.remove(); if(v.equals(goal)) break; for(String n: adj.get(v)) if(!parent.containsKey(n)) {parent.put(n,v); q.add(n);} }
        if(!parent.containsKey(goal)) return List.of(); LinkedList<String> path = new LinkedList<>(); for(String v=goal; v!=null; v=parent.get(v)) path.addFirst(v); return path;
    }

        /**
     * Immutable snapshot of the active temporal graph at a single time.
     */
    public record Snapshot(
            double time,
            Set<String> activeVertexIds,
            List<Edge4D> activeEdges,
            Map<String, List<String>> adjacency,
            int beta0,
            int beta1,
            double totalLength
    ) {
        public Snapshot {
            activeVertexIds = Set.copyOf(activeVertexIds);
            activeEdges = List.copyOf(activeEdges);

            Map<String, List<String>> copied = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> entry : adjacency.entrySet()) {
                copied.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
            adjacency = Collections.unmodifiableMap(copied);
        }
    }

    /**
     * Returns an immutable set of vertex IDs active at time t.
     */
    public Set<String> activeVertexIdsAt(double t) {
        Set<String> out = new LinkedHashSet<>();
        for (Vertex4D v : vertices.values()) {
            if (v.existsAt(t)) {
                out.add(v.id());
            }
        }
        return Collections.unmodifiableSet(out);
    }

    /**
     * Returns an immutable snapshot of the graph at time t.
     */
    public Snapshot snapshotAt(double t) {
        Map<String, List<String>> adj = adjacencyAt(t);
        return new Snapshot(
                t,
                activeVertexIdsAt(t),
                activeEdges(t),
                adj,
                connectedComponentsAt(t),
                betaOneAt(t),
                totalLengthAt(t)
        );
    }

    /**
     * Returns the undirected-style degree of a vertex at time t.
     * For directed edges, incoming and outgoing active edges are both counted.
     */
    public int degreeAt(String vertexId, double t) {
        Objects.requireNonNull(vertexId, "vertexId");
        if (!vertices.containsKey(vertexId) || !vertices.get(vertexId).existsAt(t)) {
            return 0;
        }

        int degree = 0;
        for (Edge4D e : activeEdges(t)) {
            if (e.from().equals(vertexId) || e.to().equals(vertexId)) {
                degree++;
            }
        }
        return degree;
    }

    /**
     * Returns the directed in-degree of a vertex at time t.
     * Undirected edges count as incoming to both endpoints.
     */
    public int inDegreeAt(String vertexId, double t) {
        Objects.requireNonNull(vertexId, "vertexId");
        if (!vertices.containsKey(vertexId) || !vertices.get(vertexId).existsAt(t)) {
            return 0;
        }

        int degree = 0;
        for (Edge4D e : activeEdges(t)) {
            if (e.directed()) {
                if (e.to().equals(vertexId)) degree++;
            } else {
                if (e.from().equals(vertexId) || e.to().equals(vertexId)) degree++;
            }
        }
        return degree;
    }

    /**
     * Returns the directed out-degree of a vertex at time t.
     * Undirected edges count as outgoing from both endpoints.
     */
    public int outDegreeAt(String vertexId, double t) {
        Objects.requireNonNull(vertexId, "vertexId");
        if (!vertices.containsKey(vertexId) || !vertices.get(vertexId).existsAt(t)) {
            return 0;
        }

        int degree = 0;
        for (Edge4D e : activeEdges(t)) {
            if (e.directed()) {
                if (e.from().equals(vertexId)) degree++;
            } else {
                if (e.from().equals(vertexId) || e.to().equals(vertexId)) degree++;
            }
        }
        return degree;
    }

    /**
     * Computes the geometric length of a vertex path at time t.
     * Each consecutive pair must be connected by an active edge respecting direction.
     */
    public double pathLengthAt(List<String> path, double t) {
        Objects.requireNonNull(path, "path");
        if (path.size() < 2) {
            return 0.0;
        }

        double sum = 0.0;

        for (int i = 0; i < path.size() - 1; i++) {
            String from = Objects.requireNonNull(path.get(i), "path contains null vertex");
            String to = Objects.requireNonNull(path.get(i + 1), "path contains null vertex");

            Edge4D edge = findActiveEdgeRespectingDirection(from, to, t);
            if (edge == null) {
                throw new IllegalArgumentException("No active edge from " + from + " to " + to + " at t=" + t);
            }

            sum += edgeLengthAt(edge, t);
        }

        return sum;
    }

    /**
     * Computes the shortest weighted path at time t using Dijkstra's algorithm.
     * Edge weight is Euclidean edge length at time t.
     */
    public List<String> shortestWeightedPathAt(String start, String goal, double t) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(goal, "goal");

        Set<String> active = activeVertexIdsAt(t);
        if (!active.contains(start) || !active.contains(goal)) {
            return List.of();
        }

        Map<String, Double> dist = new HashMap<>();
        Map<String, String> parent = new HashMap<>();

        for (String v : active) {
            dist.put(v, Double.POSITIVE_INFINITY);
        }
        dist.put(start, 0.0);

        PriorityQueue<String> pq = new PriorityQueue<>(Comparator.comparingDouble(dist::get));
        pq.add(start);

        Set<String> settled = new HashSet<>();

        while (!pq.isEmpty()) {
            String current = pq.poll();

            if (!settled.add(current)) {
                continue;
            }

            if (current.equals(goal)) {
                break;
            }

            for (NeighborDistance neighbor : weightedNeighborsAt(current, t)) {
                if (settled.contains(neighbor.vertexId)) {
                    continue;
                }

                double alt = dist.get(current) + neighbor.distance;
                if (alt < dist.get(neighbor.vertexId)) {
                    dist.put(neighbor.vertexId, alt);
                    parent.put(neighbor.vertexId, current);
                    pq.add(neighbor.vertexId);
                }
            }
        }

        if (!start.equals(goal) && !parent.containsKey(goal)) {
            return List.of();
        }

        LinkedList<String> path = new LinkedList<>();
        for (String v = goal; v != null; v = parent.get(v)) {
            path.addFirst(v);
            if (v.equals(start)) break;
        }

        return path.getFirst().equals(start) ? List.copyOf(path) : List.of();
    }

    private Edge4D findActiveEdgeRespectingDirection(String from, String to, double t) {
        for (Edge4D e : activeEdges(t)) {
            if (e.directed()) {
                if (e.from().equals(from) && e.to().equals(to)) {
                    return e;
                }
            } else {
                boolean forward = e.from().equals(from) && e.to().equals(to);
                boolean backward = e.from().equals(to) && e.to().equals(from);
                if (forward || backward) {
                    return e;
                }
            }
        }
        return null;
    }

    private List<NeighborDistance> weightedNeighborsAt(String vertexId, double t) {
        List<NeighborDistance> out = new ArrayList<>();

        for (Edge4D e : activeEdges(t)) {
            if (e.directed()) {
                if (e.from().equals(vertexId)) {
                    out.add(new NeighborDistance(e.to(), edgeLengthAt(e, t)));
                }
            } else {
                if (e.from().equals(vertexId)) {
                    out.add(new NeighborDistance(e.to(), edgeLengthAt(e, t)));
                } else if (e.to().equals(vertexId)) {
                    out.add(new NeighborDistance(e.from(), edgeLengthAt(e, t)));
                }
            }
        }

        return out;
    }

    private record NeighborDistance(String vertexId, double distance) {}

    private static class GraphDto {
    public List<VertexDto> vertices = new ArrayList<>();
    public List<EdgeDto> edges = new ArrayList<>();
}

private static class VertexDto {
    public String id;
    public List<TrajectoryPointDto> trajectory = new ArrayList<>();
}

private static class TrajectoryPointDto {
    public double t;
    public double x;
    public double y;
    public double z;
}

private static class EdgeDto {
    public String from;
    public String to;
    public double tStart;
    public double tEnd;
    public boolean directed;
}

private GraphDto toDto() {
    GraphDto dto = new GraphDto();

    for (Vertex4D v : vertices.values()) {
        VertexDto vd = new VertexDto();
        vd.id = v.id();

        for (Map.Entry<Double, Vec3> e : v.trajectory.entrySet()) {
            TrajectoryPointDto tp = new TrajectoryPointDto();
            tp.t = e.getKey();
            tp.x = e.getValue().x();
            tp.y = e.getValue().y();
            tp.z = e.getValue().z();

            vd.trajectory.add(tp);
        }

        dto.vertices.add(vd);
    }

    for (Edge4D edge : edges) {
        EdgeDto ed = new EdgeDto();
        ed.from = edge.from();
        ed.to = edge.to();
        ed.tStart = edge.tStart();
        ed.tEnd = edge.tEnd();
        ed.directed = edge.directed();

        dto.edges.add(ed);
    }

    return dto;
}

    public String toJson() {
    try {
        return JSON.writerWithDefaultPrettyPrinter()
                .writeValueAsString(toDto());
    } catch (JsonProcessingException e) {
        throw new IllegalStateException("Failed to serialize graph", e);
    }
}

    public static ChronoGraph4D fromJson(String json) {
    if (json == null) {
        throw new IllegalArgumentException("json cannot be null");
    }

    try {
        GraphDto dto = JSON.readValue(json, GraphDto.class);
        return fromDto(dto);
    } catch (Exception e) {
        throw new IllegalArgumentException("Invalid JSON", e);
    }
}

    private static ChronoGraph4D fromDto(GraphDto dto) {

    ChronoGraph4D graph = new ChronoGraph4D();

    for (VertexDto vd : dto.vertices) {

        graph.addVertex(vd.id);

        for (TrajectoryPointDto tp : vd.trajectory) {

            graph.setPosition(
                    vd.id,
                    tp.t,
                    tp.x,
                    tp.y,
                    tp.z
            );
        }
    }

    for (EdgeDto ed : dto.edges) {

        graph.addEdge(
                ed.from,
                ed.to,
                ed.tStart,
                ed.tEnd,
                ed.directed
        );
    }

    return graph;
}

    public void save(Path path) throws IOException {
    if (path == null) {
        throw new IllegalArgumentException("path cannot be null");
    }

    Files.writeString(
            path,
            toJson(),
            StandardCharsets.UTF_8
    );
}

    public static ChronoGraph4D load(Path path) throws IOException {
    if (path == null) {
        throw new IllegalArgumentException("path cannot be null");
    }

    String json = Files.readString(path, StandardCharsets.UTF_8);
    return fromJson(json);
}

    public void exportSnapshotCsv(double t, Path path) throws IOException {

    if (path == null) {
        throw new IllegalArgumentException("path cannot be null");
    }

    StringBuilder sb = new StringBuilder();

    sb.append("vertex_id,x,y,z,time\n");

    for (String vertexId : activeVertexIdsAt(t)) {

        Vertex4D v = vertices.get(vertexId);

        Vec3 p = v.positionAt(t);

        sb.append(vertexId)
          .append(",")
          .append(p.x)
          .append(",")
          .append(p.y)
          .append(",")
          .append(p.z)
          .append(",")
          .append(t)
          .append("\n");
    }

    sb.append("\n");

    sb.append("edge_from,edge_to,directed\n");

    for (Edge4D e : activeEdges(t)) {

        sb.append(e.from)
          .append(",")
          .append(e.to)
          .append(",")
          .append(e.directed)
          .append("\n");
    }

    Files.writeString(
            path,
            sb.toString(),
            StandardCharsets.UTF_8
    );
}



}
