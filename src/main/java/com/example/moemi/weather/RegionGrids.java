package com.example.moemi.weather;

import java.util.EnumMap;
import java.util.Map;

import com.example.moemi.lifeindex.Region;
import com.example.moemi.weather.kma.KmaGrid;

/**
 * The forecast grid cell of each region, taken at its district office.
 */
final class RegionGrids {

    private static final Map<Region, KmaGrid> GRIDS = new EnumMap<>(Region.class);

    static {
        GRIDS.put(Region.GWANGJU_GWANGSAN, KmaGrid.of(35.1396, 126.7937));
        GRIDS.put(Region.GWANGJU_BUK, KmaGrid.of(35.1741, 126.9120));
        GRIDS.put(Region.GWANGJU_SEO, KmaGrid.of(35.1520, 126.8903));
        GRIDS.put(Region.GWANGJU_NAM, KmaGrid.of(35.1329, 126.9026));
        GRIDS.put(Region.GWANGJU_DONG, KmaGrid.of(35.1461, 126.9232));
    }

    private RegionGrids() {
    }

    static KmaGrid of(Region region) {
        KmaGrid grid = GRIDS.get(region);
        if (grid == null) {
            throw new IllegalStateException("No forecast grid for region " + region);
        }
        return grid;
    }
}
