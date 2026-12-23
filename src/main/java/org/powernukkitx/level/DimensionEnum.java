package org.powernukkitx.level;

public enum DimensionEnum {

    OVERWORLD(DimensionData.overworld("minecraft:overworld", Level.DIMENSION_OVERWORLD)),
    NETHER(DimensionData.nether("minecraft:nether", Level.DIMENSION_NETHER)),
    THE_END(DimensionData.theEnd("minecraft:the_end", Level.DIMENSION_THE_END));

    private final DimensionData dimensionData;

    DimensionEnum(DimensionData dimensionData) {
        this.dimensionData = dimensionData;
    }

    public static DimensionData getDataFromId(int dimension) {
        for (DimensionEnum value : values()) {
            if (value.getDimensionData().getDimensionId() == dimension) {
                return value.getDimensionData();
            }
        }
        return null;
    }

    public DimensionData getDimensionData() {
        return this.dimensionData;
    }

    public String getName() {
        return getDimensionData().getDimensionName();
    }
}
