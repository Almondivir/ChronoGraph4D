# ChronoGraph4D
<<<<<<< HEAD
A spatiotemporal graph data structure for dynamic topology, geometry, and state evolution.
=======

Graphs model connectivity. **ChronoGraph4D models connectivity through time.**

Formal model:

```text
G4 = (V, T, E(t), Phi, A)
```

- `V`: vertices/entities
- `T`: time domain
- `E(t)`: edges active at time `t`
- `Phi: V x T -> R^3`: vertex position through time
- `A`: time-varying attributes

## Build

```bash
mvn test
```

## Install locally

```bash
mvn clean install
```

## Core algorithms

- snapshot extraction `G(t)`
- trajectory interpolation
- temporal edge validity
- connected components `beta0(t)`
- loop redundancy `beta1(t) = |E(t)| - |V(t)| + beta0(t)`
- shortest path at time `t`
- total geometric length at time `t`

## License

MIT.
>>>>>>> 1643e9a (Initial ChronoGraph4D implementation)
