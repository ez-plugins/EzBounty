package com.github.ezplugins.ezbounty.storage.model;

import com.github.ezframework.jaloquent.model.Model;

/**
 * Jaloquent {@link Model} for the {@code ezbounty_player_stats} table.
 *
 * <p>Tracks per-player bounty-placement statistics.
 * Primary key ({@code id}) = player UUID string.</p>
 *
 * <table>
 *   <caption>Column mapping</caption>
 *   <tr><th>Column</th><th>Type</th><th>Description</th></tr>
 *   <tr><td>{@code id}</td><td>VARCHAR(36) PK</td><td>Player UUID</td></tr>
 *   <tr><td>{@code bounties_placed}</td><td>BIGINT</td><td>Total bounties placed</td></tr>
 *   <tr><td>{@code total_spent_bits}</td><td>BIGINT</td><td>{@link Double#longBitsToDouble} of total spent</td></tr>
 * </table>
 */
public class PlayerStatsModel extends Model {

    public PlayerStatsModel(String id) {
        super(id);
    }

    public long getBountiesPlaced() {
        return getAs("bounties_placed", Long.class, 0L);
    }

    public void setBountiesPlaced(long value) {
        set("bounties_placed", value);
    }

    public long getTotalSpentBits() {
        return getAs("total_spent_bits", Long.class, 0L);
    }

    public void setTotalSpentBits(long value) {
        set("total_spent_bits", value);
    }
}
