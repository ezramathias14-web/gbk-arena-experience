package com.gbkarena.model;

public enum SeatStatus {
    /** Kursi bisa dipilih. */
    AVAILABLE,
    /** Kursi ditahan sementara oleh booking yang belum dibayar. */
    HELD,
    /** Kursi sudah terjual. */
    BOOKED
}
