<p align="center">
  <img src="src/main/resources/EuclaseDLSLogo.png" width="144" alt="EuclaseDLS logo">
</p>




# EuclaseDLS
<p align="center">
  <img width="800" height="431" alt="ScreenRecording2026-12-28233322-ezgif com-video-to-gif-converter" src="https://github.com/user-attachments/assets/3c631177-96e1-4b93-994f-c1d718db0391" />
</p>

EuclaseDLS is a desktop digital logic simulator by **Mongzera**. Draw a circuit, toggle its inputs, and watch signals propagate. Once a design works, turn it into a component and wire several copies together.

[Adding nodes, gates and circuits](docs/adding-components.md) | [Technical specification](docs/technical-specification.md) | [Design decisions](docs/decisions.md) | [Component guide](src/main/resources/help/components.md) | [Shortcuts](src/main/resources/help/shortcuts.md)

## Run the editor

- **Windows installer** — run the installer EXE from `target/dist/` after building.
- **Portable Windows build** — extract the entire portable ZIP and run the EXE inside the extracted folder. Keep the adjacent `app` and `runtime` folders together. Both Windows builds include Java.
- **From source** — open `pom.xml` as a Maven project, select JDK 21, import dependencies, and run [Main.java](src/main/java/com/mongzera/euclasedls/Main.java).

## Try a half adder

1. Choose **Examples > Half Adder**. Follow the two branches from A and B to the XOR and AND gates.
2. Toggle the input terminals. XOR produces the low bit of the sum. AND produces the carry. With both inputs high, the two outputs read **Carry = 1, Sum = 0**, or binary 10.
3. Press **Ctrl+S** to save the editable circuit as a `.euclase` project.
4. Choose **Create Component**, name it, check the terminal labels, and leave **Save a copy as JSON** enabled. Save in the suggested components folder.
5. Start a new project with **Ctrl+N**. Search for your component in the palette and place two copies. Each copy has independent signals.

To try a larger design, use **Load Component** with the [4-bit adder](examples/components/4-bit%20Adder.json) or [8-bit adder](examples/components/8-bit%20Adder.json). Select the loaded entry in the palette to place it. Each operand starts at bit 0. Set A0 and B0 high with all other inputs low and look for a high **Bit 1**.

## Working on the canvas

| Task | Control |
| --- | --- |
| Connect or disconnect | Click an output, then an input. Right-click an input to disconnect. |
| Branch a wire | Shift-click the wire, then click another input. |
| Navigate | Middle-drag to pan, scroll to zoom, Ctrl+0 to fit, Home to reset. |
| Edit a terminal or note | Double-click or press F2. |
| Arrange a selection | Ctrl+D duplicates, Ctrl+R rotates, Ctrl+G toggles grid snapping. |
| Undo or redo | Ctrl+Z or Ctrl+Y. |
| Open shortcuts | F1 |

For a blinking light, connect **OSCILLATOR** to **LED**. Right-click the oscillator to set HIGH and LOW independently from 1 to 10,000 ms each. Both default to 500 ms. For a short flash every 1,000 ms, use 100 ms HIGH and 900 ms LOW. The face displays the full cycle. Left-click to stop at LOW or resume.

For oscillator and delay timing, type a whole number of milliseconds, drag the slider, or use **-** and **+** to adjust by 1 ms. Select **OK** to apply.

To see a delay, wire a push button directly to one LED and through **DELAY** to a second LED. Press and release the button. The second LED repeats the pulse 500 ms later. Right-click the delay block to choose 1 to 10,000 ms in 1 ms steps.

Use splitters and combiners for **2 to 32 bit buses**. Bus inputs accept decimal, binary (`0b1010`), and hexadecimal (`0xA`). The built-in examples include a bus and an SR latch. Orange signals indicate that propagation reached a per-node limit. Change an input or disconnect the feedback path to retry.

## Files and recovery

| File or folder | Purpose |
| --- | --- |
| `*.euclase` | Editable project with layout, wiring, input settings, and view. Open through **File > Open Project**. |
| `*.json` | Reusable logic with ordered pins and embedded subcircuits. Import through **Load Component**. |
| `~/EuclaseDLS/components/` | Library scanned at startup and on **Refresh**. |
| `~/EuclaseDLS/components/Deleted/` | Archived library components. Move a file back up one level and refresh to restore it. |
| `~/EuclaseDLS/help/` | Local Markdown edits made with **Edit Markdown** in Help. Remove an override to use the bundled page again. |

`~` means your user home folder. Right-click a custom palette entry to remove it. External files and instances already placed on the canvas stay intact. Deleting a canvas component removes its attached wires after confirmation and supports Undo.

## Build and test

For Windows packaging, point `JAVA_HOME` at JDK 21 and put Maven on PATH. The script also checks IntelliJ IDEA's bundled Maven under Program Files. The first build needs network access for uncached dependencies and WiX 3.14.1 if absent.

```powershell
.\build.cmd             # Test, build the JAR, and package Windows distributions
.\build.cmd -JarOnly    # Test and build the application JAR without WiX
.\build.cmd -Offline    # Use cached dependencies and existing WiX tools
```

The installer and portable ZIP appear in `target/dist/`. The unpacked app is under `target/portable/`. The Maven JAR requires its dependencies on the classpath.

For the test suite alone, run `mvn test "-Djava.awt.headless=true"` with JDK 21. See the [technical specification](docs/technical-specification.md) for implementation details and [design decisions](docs/decisions.md) for the trade-offs behind them.
