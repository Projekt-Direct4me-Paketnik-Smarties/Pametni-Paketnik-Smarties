# TSP project explained, step by step

## Step 1: Loading the `.tsp` files

**Code:** `loadData` in `TSP/src/problems/TSP.java`
**Check:** run `TSP/src/LoadTest.java`

### The goal

Turn a text file into objects the algorithm can use. After loading, a `TSP` object has:

| Field | Meaning |
|---|---|
| `name` | name of the problem, e.g. `eil101` |
| `numberOfCities` | number of cities (`DIMENSION` in the file) |
| `cities` | list of `City` objects, each with `index`, `x`, `y` |
| `weights` | table of distances, only for matrix files (otherwise `null`) |
| `distanceType` | how distances are calculated: `EUCLIDEAN` or `WEIGHTED` |
| `start` | the starting city, always the one at index 0 |

### The two kinds of files

**`EUC_2D`: the file gives coordinates** (eil101, a280, pr1002, dca1389).
The distance is not in the file. We calculate it from `x` and `y` in step 2.

```
NAME : eil101
DIMENSION : 101
EDGE_WEIGHT_TYPE : EUC_2D
NODE_COORD_SECTION
1 41 49          <- city number, x, y
2 35 17
...
EOF
```

**`EXPLICIT` + `FULL_MATRIX`: the file gives the distances** (bays29, direct4me).
Row = from, column = to, so `weights[2][5]` is the distance from city 2 to city 5.

```
DIMENSION: 29
EDGE_WEIGHT_TYPE: EXPLICIT
EDGE_WEIGHT_FORMAT: FULL_MATRIX
EDGE_WEIGHT_SECTION
0 107 241 190 ...    <- distances from city 0 to every city
107 0 148 137 ...    <- distances from city 1 to every city
...
```

In the Direct4.me files `weights[0][1]` and `weights[1][0]` are different (231946 m and 231566 m),
because the road there and the road back are not always the same. This is an *asymmetric* TSP.

`bays29` also has a `DISPLAY_DATA_SECTION` with coordinates. They are only for drawing;
the distances still come from the matrix. The Direct4.me files have no coordinates.

### How `loadData` works

1. **Read all lines.** `getResourceAsStream` looks for the file on the classpath. That is why the
   `.tsp` files are in `TSP/resources`, which is marked as Resources Root in IntelliJ.
2. **Go through the lines one by one.**
   - A line that starts with a **letter** is a keyword, such as `DIMENSION : 101`. We split it at `:`
     and store the values we need.
   - A keyword ending in `_SECTION` means data follows. We remember it in the variable `section`.
   - A line that starts with a **number** is data. `section` tells us whether it is a matrix row or a
     city with coordinates.
3. **Choose the distance type** and check that the file was complete. If something is missing, the
   program stops with an error instead of calculating with wrong data.
4. **Set the starting city.**

### Details worth knowing

- **Numbering:** cities in the file start at 1, Java lists start at 0. City `1` in the file has index `0`,
  which is why the code has `- 1`.
- **Filling the matrix:** we count the values we have read. For value number `k` and `n` cities, the row is
  `k / n` and the column is `k % n`. With `n = 29`, value 30 goes to row 1, column 1. This works even if
  a row is split over several lines in the file.
- **`split("\\s+")`** splits at one or more spaces, because the files align numbers with extra spaces.
- **`split(":", 2)`** splits only at the first `:`, so a value may contain another one.

### What `LoadTest` should print

- `eil101`: 101 cities, first city (41, 49), last city (35, 35)
- `bays29`: 29 cities, weight 0 -> 1 is 107
- `direct4me_razdalja`: 126 cities, weight 0 -> 1 is 231946, weight 1 -> 0 is 231566

You can open the `.tsp` files and compare the numbers yourself.

### Questions to test yourself

1. Why is `weights` `null` for `eil101`?
2. Why do we need the variable `section`?
3. Where does matrix value number 60 go if there are 29 cities? *(row 2, column 2)*

---

## Step 2: Distances and random tours

**Code:** `calculateDistance`, `evaluate` and `generateTour` in `TSP/src/problems/TSP.java`

### Distance between two cities

- **`EUCLIDEAN`**: Pythagoras, `sqrt(dx² + dy²)`, rounded to the nearest integer. The rounding is part of
  the `EUC_2D` definition in `tsplib95.pdf`.
- **`WEIGHTED`**: read `weights[from][to]`. The order matters, because the Direct4.me matrix is asymmetric.

### What is a tour?

One `Tour` is one possible solution (an *individual*). Its length is its *fitness*: shorter is better.

The starting city is **not stored** in `path`, because it is always first and last. So for 29 cities the path
has 28 cities. This is why `evaluate` differs a little from the template: it goes to the end of `path`,
not to `numberOfCities`.

```
start -> path[0] -> path[1] -> ... -> path[27] -> start
```

`evaluate` also increases `numberOfEvaluations`. The algorithm uses this counter to know when to stop.

### A random tour

`generateTour` puts all cities except the start in order and shuffles them (Fisher-Yates): go from the end to
the beginning and swap each city with a random one before it (or itself). Every order is equally likely.

### Why `RandomUtils`?

A random generator started with the same **seed** always gives the same numbers. If all randomness comes from
`RandomUtils`, the same seed always gives the same result, so errors can be repeated and found.

---

## Step 3: The genetic algorithm

**Code:** `execute` in `TSP/src/algorithms/GA.java`

1. Create `popSize` random tours: the first *population*.
2. Create a new generation (`offspring`):
   - copy the best tour (**elitism**),
   - choose two parents (**tournament selection**),
   - with probability `cr` cross them (**PMX**), otherwise copy them,
   - with probability `pm` swap two cities (**swap mutation**).
3. Evaluate the new tours and remember the best.
4. The offspring become the population. Repeat until `maxEvaluations` is reached.

### Elitism

The best tour is copied to index 0 of every new generation, and mutation starts at index 1. So the best result
can never get worse. We must use `clone()`: otherwise two variables would point to the same tour, and changing
one would change the other.

### Tournament selection

Pick two different random tours and return the shorter one. Good tours become parents more often, but weaker
ones still have a chance, which keeps the population varied. The two parents must also be different, because
crossing a tour with itself changes nothing.

### Evaluating only what changed

`setCity` sets the distance to `Double.MAX_VALUE`, which means "not valid any more". A tour that was only copied
still has its correct distance, so we do not waste an evaluation on it (`isEvaluated`).

---

## Step 4: Swap mutation

**Code:** `swapMutation` in `TSP/src/algorithms/GA.java`

Choose two different positions and swap the cities:

```
before:  1 2 3 4 5 6 7 8
              ^     ^
after:   1 2 6 4 5 3 7 8
```

Every city is still there exactly once, so the tour stays valid. Mutation brings in new orders that crossover
alone could not create.

---

## Step 5: PMX crossover

**Code:** `pmx` and `createChild` in `TSP/src/algorithms/GA.java`

We cannot simply take half of each parent, because some cities would appear twice and others would be missing.
PMX repairs this with a mapping.

### Example

Positions are counted from 0. The random segment is positions 3 to 5.

```
position:   0 1 2   3 4 5   6 7
parent 1:   1 2 3 | 4 5 6 | 7 8
parent 2:   3 7 5 | 1 6 8 | 2 4
```

**1. Copy the segment from parent 1:**

```
child:      _ _ _ | 4 5 6 | _ _
```

**2. Fill the other positions from parent 2.** If a city is already in the segment, look at what parent 2 has
at the position of that city, and repeat until the city is not in the segment:

| Position | Parent 2 has | In segment? | Result |
|---|---|---|---|
| 0 | 3 | no | **3** |
| 1 | 7 | no | **7** |
| 2 | 5 | yes, at 4 -> parent 2 has 6 there; yes, at 5 -> parent 2 has 8 there | **8** |
| 6 | 2 | no | **2** |
| 7 | 4 | yes, at 3 -> parent 2 has 1 there | **1** |

```
child 1:    3 7 8 | 4 5 6 | 2 1
```

The second child is made the same way with the parents exchanged: `4 2 3 | 1 6 8 | 7 5`.

In the code, the array `position` tells us immediately where in the segment a city is (`-1` = not there).
Without it we would have to search the whole segment every time, which is slow for 1389 cities.

---

## Step 6: Benchmarks (task 4.1)

**Run:** `TSP/src/TSPTest.java` (about 5 minutes)

Settings from the assignment: 30 runs, `maxFes` = 1000 × number of cities, population 100, crossover 0.8,
mutation 0.1. The best distance of each run is one line in `results/Smarties_<problem>.txt`.

The assignment says to test with the default seed and, when testing is finished, to call `setSeedFromTime()` at
the start. That is why it is the first line in `main`. Comment it out to get the same results every time.

### Our results

| Problem | Best | Average | Known optimum |
|---|---|---|---|
| bays29 | 2137 | 2448 | 2020 |
| eil101 | 959 | 1096 | 629 |
| a280 | 8355 | 9196 | 2579 |
| pr1002 | 1642228 | 1718072 | 259045 |
| dca1389 | 41040 | 44142 | 5085 |

A new run gives slightly different numbers, because the seed comes from the clock.

We do not reach the optimum, and the difference grows with the number of cities. The parameters are fixed by the
assignment, 1000 evaluations per city is little for large problems, and with these operators the population soon
becomes very similar (*premature convergence*), and one swap is then often not enough to improve the tour.

---

## Step 7: Live drawing (task 4.2)

**Run:** `TSP/src/ui/TourVisualizer.java`

Choose a file and click **Zaženi**. The window reads the `.tsp` file directly and writes no files.

- **How does it know about a better tour?** `GA` has a `BestListener`. Every time `evaluate` finds a new best
  tour, it calls `newBest`, and the window redraws. The GA itself knows nothing about windows, so the same
  class can be used in the Android app.
- **Why a separate thread?** The window can only react to clicks if its thread is free. So the GA runs in its
  own thread and sends every drawing back with `SwingUtilities.invokeLater`.
- **Why a delay?** `bays29` is solved in a fraction of a second. **Zamik** pauses after every improvement so we
  can see it.
- **Drawing:** the coordinates are scaled to the window size. `y` is turned around, because on the screen it
  grows downwards.
- **Direct4.me:** its files contain only the matrix, so the positions come from
  `GeolocateScript/koordinate.csv`. The lines are straight; the distances are still real road distances.

---

## Step 8: The Direct4.me problem (task 4.3)

### The data

`GeolocateScript/geo_tsp.py` already prepared it:

1. **Geocoding** (Nominatim): address -> coordinates, saved in `koordinate.csv`.
2. **Matrices** (OSRM, one of the alternatives named in the assignment): road distance in metres and time in
   seconds, for both directions, saved as two `FULL_MATRIX` files.

The matrices exist, so the script does not have to be run again. If you do run it, it writes the `.tsp` files
into the folder it is started from; they belong in `TSP/resources/`.

### The search

**Run:** `TSP/src/RealProblem.java` (roughly 10-15 minutes for both)

1. **Try parameters:** 3 population sizes × 3 crossover × 3 mutation probabilities = 27 combinations, 5 runs of
   5 million evaluations each. All averages are saved in `..._parameters.csv`.
2. **Final search:** the combination with the best average gets 30 runs with 10 million evaluations.
3. **Save:** 30 results in `Smarties_direct4me_....txt`, the best route with addresses in `..._route.txt`.

We compare averages and not the best run, because one run can simply be lucky.

### Our results

| | Best | Average | Chosen parameters (population, crossover, mutation) |
|---|---|---|---|
| Distance | 2158 km | 2448 km | 3000, 0.95, 0.1 |
| Time | 37 h 18 min | 41 h 24 min | 3000, 0.95, 0.2 |

In the parameter test, the settings from task 4.1 (100, 0.8, 0.1) had an average of 3376 km and 53 h 34 min;
the best settings had 2329 km and 41 h 17 min with the same number of evaluations.

A large population works much better here: it keeps more different tours, so it does not get stuck so soon.

---

## What is still missing

**Task 4.3.1, the Android part (6 points, mandatory):** choosing cities in a RecyclerView, GA settings, distance or
time, and a map with the route drawn along roads. `GA.java`, `TSP.java` and `RandomUtils.java` use only plain Java,
so they can be copied into the app.

## Questions to test yourself

1. Why is the starting city not in `path`?
2. Why does mutation start at index 1?
3. What would happen without `clone()` in elitism?
4. Why can we not take the first half of parent 1 and the second half of parent 2?
5. In the PMX example, why does child 1 get 8 at position 2?
6. What is the difference between `cr` and `pm`?
7. Why do we use a separate thread in the visualizer?
