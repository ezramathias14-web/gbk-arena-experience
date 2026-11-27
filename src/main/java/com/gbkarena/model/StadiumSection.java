package com.gbkarena.model;

import jakarta.persistence.*;

/**
 * Kategori tribun (VVIP, VIP, WEST, EAST, NORTH, SOUTH).
 * Harga disimpan dalam Rupiah penuh (long) agar tidak ada pembulatan floating point.
 */
@Entity
@Table(name = "stadium_section")
public class StadiumSection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 60)
    private String name;

    /** Warna HEX untuk 3D, denah 2D dan legenda. */
    @Column(nullable = false, length = 9)
    private String color;

    @Column(nullable = false)
    private long price;

    /** Jumlah blok di kategori ini. */
    private int blockCount;
    private int rowsPerBlock;
    private int seatsPerRow;

    @Column(length = 300)
    private String positionInfo;

    private boolean premium;

    /** Pintu masuk & area, mis. "Gate 1 · Royal Lounge". */
    @Column(length = 80)
    private String gateInfo;

    private int sortOrder;

    protected StadiumSection() { }

    public StadiumSection(String code, String name, String color, long price, int blockCount, int rowsPerBlock,
                          int seatsPerRow, String positionInfo, boolean premium, int sortOrder) {
        this.code = code;
        this.name = name;
        this.color = color;
        this.price = price;
        this.blockCount = blockCount;
        this.rowsPerBlock = rowsPerBlock;
        this.seatsPerRow = seatsPerRow;
        this.positionInfo = positionInfo;
        this.premium = premium;
        this.sortOrder = sortOrder;
    }

    /** Kapasitas simulasi = blok x baris x kursi. */
    public int getCapacity() { return blockCount * rowsPerBlock * seatsPerRow; }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getColor() { return color; }
    public long getPrice() { return price; }
    public void setPrice(long price) { this.price = price; }
    public int getBlockCount() { return blockCount; }
    public int getRowsPerBlock() { return rowsPerBlock; }
    public int getSeatsPerRow() { return seatsPerRow; }
    public String getPositionInfo() { return positionInfo; }
    public void setName(String name) { this.name = name; }
    public String getGateInfo() { return gateInfo; }
    public void setGateInfo(String gateInfo) { this.gateInfo = gateInfo; }
    public boolean isPremium() { return premium; }
    public int getSortOrder() { return sortOrder; }
}
