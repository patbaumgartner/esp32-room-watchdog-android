package com.patbaumgartner.android.roomwatchdog.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmByteAlignerTest {

    @Test
    fun `even length read has no carry after finalize`() {
        val aligner = PcmByteAligner()
        val buffer = ByteArray(4096)

        // No carry initially, so just read directly
        val prepared = aligner.prepareRead(buffer, 0, 1024)
        assertEquals(1024.0, prepared.toDouble())

        // Write 1024 bytes (no prior carry)
        for (i in 0 until 1024) {
            buffer[i] = i.toByte()
        }

        val toProcess = aligner.finalizeRead(buffer, 1024)
        assertEquals(1024, toProcess.toDouble())
        assertFalse("even read should not have carry", aligner.hasCarry)
    }

    @Test
    fun `odd length read creates a carry byte`() {
        val aligner = PcmByteAligner()
        val buffer = ByteArray(4096)

        // First read: odd length
        val prepared1 = aligner.prepareRead(buffer, 0, 101)
        for (i in 0 until 101) buffer[i] = i.toByte()

        val aligned1 = aligner.finalizeRead(buffer, prepared1)
        assertEquals(100, aligned1.toDouble())
        assertTrue("odd read should have carry", aligner.hasCarry)

        // Next read: prepare with carry
        val prepared2 = aligner.prepareRead(buffer, 0, 100)
        assertEquals(101.0, prepared2.toDouble()) // 1 carry + 100 new

        // Write 100 new bytes
        for (i in 0 until 100) {
            buffer[i] = (200 + i).toByte()
        }

        val aligned2 = aligner.finalizeRead(buffer, prepared2)
        assertEquals(100, aligned2.toDouble())
    }

    @Test
    fun `sample alignment is preserved across read boundaries`() {
        // Simulate feeding known PCM 16-bit little-endian samples split at odd boundaries
        // Original bytes: 01 02 03 04 05 06 07 08 09 0A 0B 0C (12 bytes = 6 samples)

        val aligner = PcmByteAligner()
        val buffer = ByteArray(4096)
        val resultBytes = mutableListOf<Byte>()

        // Read 1: 5 bytes (odd), processes 4, carries 1
        val prepared1 = aligner.prepareRead(buffer, 0, 5)
        for (i in 0 until 5) buffer[i] = (0x01 + i).toByte()
        val aligned1 = aligner.finalizeRead(buffer, prepared1)
        assertEquals(4, aligned1.toDouble())
        for (i in 0 until aligned1) resultBytes.add(buffer[i])

        // Read 2: prepare with carry, read 7 new bytes, total 8
        val prepared2 = aligner.prepareRead(buffer, 0, 7)
        // buffer[0] now has the carry (0x05)
        for (i in 0 until 7) buffer[i] = (0x06 + i).toByte()
        val aligned2 = aligner.finalizeRead(buffer, prepared2)
        assertEquals(8, aligned2.toDouble())
        for (i in 0 until aligned2) resultBytes.add(buffer[i])

        // Verify the aligned bytes preserve sample order
        // First read's aligned: 01 02 03 04
        // Second read's aligned: 05 06 07 08 09 0A 0B 0C
        assertEquals(12, resultBytes.size)
        assertEquals(0x01.toByte(), resultBytes[0])
        assertEquals(0x02.toByte(), resultBytes[1])
        assertEquals(0x03.toByte(), resultBytes[2])
        assertEquals(0x04.toByte(), resultBytes[3])
        assertEquals(0x05.toByte(), resultBytes[4])
        assertEquals(0x06.toByte(), resultBytes[5])
        assertEquals(0x07.toByte(), resultBytes[6])
        assertEquals(0x08.toByte(), resultBytes[7])
        assertEquals(0x09.toByte(), resultBytes[8])
        assertEquals(0x0A.toByte(), resultBytes[9])
        assertEquals(0x0B.toByte(), resultBytes[10])
        assertEquals(0x0C.toByte(), resultBytes[11])
    }

    @Test
    fun `reset clears carry state`() {
        val aligner = PcmByteAligner()

        // Cause a carry
        val buffer = ByteArray(4096)
        val prepared = aligner.prepareRead(buffer, 0, 5)
        for (i in 0 until 5) buffer[i] = i.toByte()
        aligner.finalizeRead(buffer, prepared)

        assertTrue("should have carry after odd read", aligner.hasCarry)

        // Reset
        aligner.reset()

        assertFalse("should not have carry after reset", aligner.hasCarry)

        // Next even read should start fresh
        val prepared2 = aligner.prepareRead(buffer, 0, 4)
        assertEquals(4.0, prepared2.toDouble())
    }

    @Test
    fun `multiple odd reads preserve alignment`() {
        // Simulate a stream that delivers odd-length chunks repeatedly
        val aligner = PcmByteAligner()
        val buffer = ByteArray(4096)

        var totalAligned = 0
        repeat(10) {
            val chunkSize = 101 // Always odd
            val prepared = aligner.prepareRead(buffer, 0, chunkSize)
            for (i in 0 until chunkSize) {
                buffer[i] = (totalAligned + i).toByte()
            }
            val aligned = aligner.finalizeRead(buffer, prepared)
            totalAligned += aligned
        }

        // After 10 reads of 101 bytes each:
        // - Each prepares 102 bytes (1 carry + 101 new)
        // - Each processes 102 bytes (51 samples)
        // Total: 510 bytes aligned, no carry at end (odd+odd=even each pair)
        assertEquals(510, totalAligned)
    }

    @Test
    fun `very short read of 1 byte is handled correctly`() {
        val aligner = PcmByteAligner()
        val buffer = ByteArray(4096)

        // Read 1 byte (odd)
        val prepared1 = aligner.prepareRead(buffer, 0, 1)
        buffer[0] = 0x01.toByte()
        val aligned1 = aligner.finalizeRead(buffer, prepared1)
        assertEquals(0, aligned1.toDouble())
        assertTrue(aligner.hasCarry)

        // Next read: prepare with carry
        val prepared2 = aligner.prepareRead(buffer, 0, 2)
        buffer[0] = 0x01.toByte() // carry
        buffer[1] = 0x02.toByte()
        buffer[2] = 0x03.toByte()
        val aligned2 = aligner.finalizeRead(buffer, prepared2)
        assertEquals(2, aligned2.toDouble())
    }

    @Test
    fun `zero length read is handled correctly`() {
        val aligner = PcmByteAligner()
        val buffer = ByteArray(4096)

        // Read 0 bytes
        val prepared = aligner.prepareRead(buffer, 0, 0)
        assertEquals(0.0, prepared.toDouble())

        val aligned = aligner.finalizeRead(buffer, 0)
        assertEquals(0, aligned.toDouble())
    }
}