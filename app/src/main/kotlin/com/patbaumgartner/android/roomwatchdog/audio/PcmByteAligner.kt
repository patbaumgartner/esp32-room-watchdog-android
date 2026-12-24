package com.patbaumgartner.android.roomwatchdog.audio

/**
 * Pure, testable PCM byte alignment that handles short reads and odd-length buffers.
 * Wraps leftover bytes between reads so 16-bit PCM samples are never split.
 * The aligner manages a working buffer and handles byte carry across reads.
 *
 * Usage:
 * ```
 * val aligner = PcmByteAligner()
 * val buffer = ByteArray(BUFFER_SIZE)
 * while (true) {
 *     val read = aligner.readIntoBuffer(source, buffer)
 *     val aligned = aligner.finalizeRead(buffer, read)
 *     // process aligned bytes
 * }
 * ```
 */
class PcmByteAligner {

    private var carryByte: Byte = 0
    private var hasCarryInternal = false

    /**
     * Returns true if there is a pending carry byte from the previous read.
     */
    val hasCarry: Boolean get() = hasCarryInternal

    /**
     * Prepares a buffer for the next read by placing any carry byte at position [offset].
     * Returns the total usable length including the carry byte if present.
     * The caller should write new data starting at buffer[offset + 1] if hasCarry is true.
     *
     * This is designed for use with InputStream.read(buffer, offset, length) where
     * the offset is chosen to accommodate the carry byte.
     */
    fun prepareRead(buffer: ByteArray, offset: Int, actualRead: Int): Int {
        if (hasCarryInternal) {
            buffer[offset] = carryByte
            // Return offset + 1 + actualRead
            return 1 + actualRead
        }
        return actualRead
    }

    /**
     * After reading, updates state and returns how many aligned bytes are valid for processing.
     * If the total produced an odd count, saves the trailing byte.
     */
    fun finalizeRead(buffer: ByteArray, totalLength: Int, offset: Int = 0): Int {
        val sampleCount = totalLength / 2
        val samplesToWrite = sampleCount * 2

        // Determine if we have a leftover byte
        val leftover = totalLength % 2
        if (leftover == 1) {
            carryByte = buffer[offset + totalLength - 1]
            hasCarryInternal = true
        } else {
            hasCarryInternal = false
        }

        return samplesToWrite
    }

    /**
     * Resets the aligner state, discarding any carry byte.
     */
    fun reset() {
        hasCarryInternal = false
    }
}