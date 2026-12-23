package com.einsteinmods.festiveseasons.core;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.function.LongConsumer;

/**
 * Blocks whose snow is about to change: just outside, waiting for it, or just under a roof, about
 * to lose it. Packed positions, each with the time the change comes. One thread writes (the
 * client's), any thread may ask ({@link #contains}: the chunk meshing ones). A fixed table: every
 * position lives in one of {@link #PROBES} neighbouring slots, so nothing is allocated, a removal
 * is one write and memory never grows (48 KB). Past {@link #MAX_BLOCKS} new blocks are not
 * remembered and change at once.
 */
public final class FreshBlocks {
  /** Half the table, so a free slot is almost always near. */
  public static final int MAX_BLOCKS = 2_048;

  private static final int SLOTS = 2 * MAX_BLOCKS;
  private static final int PROBES = 16;

  /** Never a real position: its x lies outside any world. */
  private static final long EMPTY = Long.MIN_VALUE;

  /** Spreads neighbouring positions over the table (2^64 / golden ratio). */
  private static final long SPREAD = 0x9E37_79B9_7F4A_7C15L;

  private final AtomicLongArray positions;
  private final int[] settleTimes = new int[SLOTS];
  private volatile int count;

  public FreshBlocks() {
    long[] empty = new long[SLOTS];
    Arrays.fill(empty, EMPTY);
    positions = new AtomicLongArray(empty);
  }

  /** Remembers {@code position} until {@code settleTime}; a known one starts again. */
  public void add(long position, int settleTime) {
    int first = firstSlot(position);
    int free = -1;
    for (int probe = 0; probe < PROBES; probe++) {
      int slot = (first + probe) & (SLOTS - 1);
      long found = positions.get(slot);
      if (found == position) {
        settleTimes[slot] = settleTime;
        return;
      }
      if (found == EMPTY && free < 0) {
        free = slot;
      }
    }
    if (free >= 0 && count < MAX_BLOCKS) {
      settleTimes[free] = settleTime;
      positions.set(free, position);
      changeCount(1);
    }
  }

  /** True while {@code position} waits. One volatile read when no block is fresh. */
  public boolean contains(long position) {
    if (count == 0) {
      return false;
    }
    int first = firstSlot(position);
    for (int probe = 0; probe < PROBES; probe++) {
      if (positions.get((first + probe) & (SLOTS - 1)) == position) {
        return true;
      }
    }
    return false;
  }

  /** Forgets {@code position}; true if it was waiting. */
  public boolean remove(long position) {
    if (count == 0) {
      return false;
    }
    int first = firstSlot(position);
    for (int probe = 0; probe < PROBES; probe++) {
      int slot = (first + probe) & (SLOTS - 1);
      if (positions.get(slot) == position) {
        positions.set(slot, EMPTY);
        changeCount(-1);
        return true;
      }
    }
    return false;
  }

  /** Forgets every block whose time has come and hands it to {@code settled}. */
  public void settle(int now, LongConsumer settled) {
    if (count == 0) {
      return;
    }
    for (int slot = 0; slot < SLOTS; slot++) {
      long position = positions.get(slot);
      if (position != EMPTY && settleTimes[slot] <= now) {
        positions.set(slot, EMPTY);
        changeCount(-1);
        settled.accept(position);
      }
    }
  }

  public void clear() {
    if (count == 0) {
      return;
    }
    for (int slot = 0; slot < SLOTS; slot++) {
      positions.set(slot, EMPTY);
    }
    count = 0;
  }

  public int count() {
    return count;
  }

  /** Only the writing thread changes the count. */
  @SuppressWarnings("NonAtomicOperationOnVolatileField")
  private void changeCount(int by) {
    count = count + by;
  }

  private static int firstSlot(long position) {
    return (int) ((position * SPREAD) >>> 40) & (SLOTS - 1);
  }
}
