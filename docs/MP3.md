# MP3 encoder

`Mp3Encoder` is our own MPEG-1 Layer III encoder in Kotlin (44.1 kHz, stereo, constant 128 to 320 kbps).

## Provenance

- The algorithm (polyphase filter bank, MDCT, alias reduction, power-law quantiser, bitstream layout) follows the published standard ISO/IEC 11172-3.
- The Huffman trees, scalefactor band widths, `scalefac_compress` table and window values come from
  [minimp3](https://github.com/lieff/minimp3) by lieff, dedicated to the public domain under CC0 1.0. minimp3 is a decoder; our encoding tables are derived
  from its decoding trees at start-up.
- No code from LAME, Shine or any other encoder was used or consulted.

## How it works

1. 32-band polyphase filter bank, then an 18-line MDCT per band. An attack in the subband energies switches to three short windows,
   with the start and stop windows the standard requires around them. Both channels always switch together.
2. A masking threshold per scalefactor band: energy spread over neighbouring bands on the Bark scale, more distance for tonal bands, never below the threshold in quiet.
3. The step size of every band is calculated directly from the noise it may carry, which gives the scalefactors. One search over the global gain then
   moves all noise up or down together until the bits fit. This replaces the two nested loops of the standard.
4. Left/right or mid/side is chosen per frame by the estimated number of bits.
5. The bit reservoir (up to 511 bytes) moves bits from easy frames to hard ones.
6. An Info frame holds length, seek table, encoder delay (528 samples) and padding, so players that honour it return exactly the original samples.
   Its version field starts with `Lavc` because ffmpeg reads delay and padding only after an identifier it knows. The ID3 `TSSE` field names the real encoder.

Lowpass: 16 kHz at 128, 17 at 160, 18 at 192, 19 at 224, 20 at 256 and 320 kbps.

## Checks

The unit tests contain a separate decoder written from the formulas of the standard. They check bitstream structure, checksums, exact length, alignment,
signal-to-noise ratio, level up to 16 kHz, pre-echo and hostile input at every bit rate. Where ffmpeg is installed it must decode without a warning and agree with that decoder.
Nobody has done a formal listening test yet.

## Not done

Intensity stereo, mixed blocks, scalefactor sharing between granules, variable bit rate, other sample rates.
