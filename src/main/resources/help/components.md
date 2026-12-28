## Buses and displays

- **Buses** Choose 2-32 bits at placement. Bit 0 is first.
- **Bus input** Click the value to enter decimal, 0b binary, or 0x hex.
- **Bus output** Exposes a bus on a reusable component.
- **Displays** BIN, DEC and HEX show unsigned values.
- **Splitter** Bus to individual bits. Combiner reverses this.
- **Edit menu** Group numbered pins when placing components (A0, A1, ...).

## Feedback

- **Feedback** Orange indicates a node hit the per-tick change limit. Change its input or disconnect the loop to retry.
- **NOR SR latch** Pulse Set or Reset separately. Both HIGH is invalid.

## Inputs and indicators

- **Timing controls** For oscillator and delay timing, type a whole number of milliseconds, drag the slider, or use **-** and **+** to adjust by 1 ms. Select **OK** to apply.
- **Delay** Repeats each input transition after 500 ms by default. Right-click the block to select 1 to 10,000 ms in 1 ms steps. Changing the setting clears pending transitions and starts a new wait for the current input.
- **Oscillator** Right-click to set HIGH and LOW durations from 1 to 10,000 ms each. Both default to 500 ms. Use arrow keys for 1 ms adjustments. The face shows the full cycle. Click to stop at LOW or resume. Component export exposes a clock input.
- **Push Button** Hold to drive HIGH. Release to return to LOW.
- **LED** Lights when the input is HIGH.
- **7-Segment** Active HIGH. Pins a-f run clockwise from the top. Pin g is the middle.
- **Buffer** Copies its input. HIGH and LOW are fixed sources.

## Logic and arithmetic

- **Words** Bit 0 is the least significant bit. A inputs precede B inputs.
- **Subtractors** A - B - Bin. Bout indicates an unsigned borrow.
- **Multiplexer** Select 0 chooses A, 1 chooses B.
- **Demultiplexer** Select routes Data to Y0 or Y1.
- **Encoder** Use one active input D0-D3. Valid indicates any active input.
- **Decoder** A1:A0 selects one of Y0-Y3.
- **Comparator** Unsigned four-bit comparison.
- **Shifter** Shift one position with zero fill. Right = 1 shifts right. Out is the bit shifted out.
- **ALU** Op1:Op0 selects 00 add, 01 subtract, 10 AND, 11 OR. Carry/Borrow is LOW for logic operations. Zero tests the result.

## Component export

Component export uses buttons as inputs. Use output terminals for outputs. LED and display indicators stay in the project.
