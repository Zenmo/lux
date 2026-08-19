/**
 * Everything that decides whether a change moved a number. <b>The package name spans both
 * source sets, and the two halves do different jobs</b> - which is the most useful thing to
 * know here, because a reader who opens only one of them draws the wrong conclusion about
 * what is actually gated.
 *
 * <ul>
 *   <li><b>{@code src/main} - one class, {@link energy.lux.parity.ParityHarness}.</b> A
 *       diagnostic with a {@code main()}: it diffs a golden master captured from AnyLogic
 *       against a headless run across four levels (config, per-timestep trace, aggregate
 *       KPIs, balance closure) and reports the FIRST divergence with a drill-down. It lives
 *       in {@code src/main} rather than {@code src/test} because it is an executable tool
 *       driven from the command line and from scripts, not a JUnit case.</li>
 *   <li><b>{@code src/test} - the anchors.</b> {@code BusinessparkAnchorTest},
 *       {@code WoonwijkAnchorTest} and {@code RngResetOrderIndependenceTest} are what
 *       {@code ./gradlew :parity:test} runs, and what a merge is actually gated on. They
 *       compare the four totals bit-exactly, with a balance-closure sentinel; a one-ULP
 *       change turns them red, which is the intent.</li>
 * </ul>
 *
 * <p><b>What the anchors cannot see.</b> They execute only the paths the two demo datasets
 * reach. An enum literal reordered on an unused enum, a field moved in a class no dataset
 * instantiates, a dead branch rewritten - all of those pass green. That blind spot is why
 * layout work in this repo is gated by {@code tools/order_check.py} (a static comparison of
 * enum sequences, field sequences and per-method body token sequences) IN ADDITION to these
 * tests, and never by these tests alone.
 *
 * <p><b>{@code --anchors-only} buys memory, not time.</b> Measured 2026-07-25 on JDK 25: both
 * projects together go from 61.4 s to 55.0 s, about 10 percent, because the cost is the model
 * build and the simulated year rather than the parity document. What does change is the heap
 * floor, 6 GB down to 2 GB - and since RAM is the concurrency mutex for anchor-gated
 * sessions, that is what lifts the ceiling from 2 concurrent runs to 4 or more.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 * 
 * -> Can be removed ones the port is complete.
 */
package energy.lux.parity;
