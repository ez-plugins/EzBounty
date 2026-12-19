package com.github.ezplugins.ezbounty.storage.model;

import com.github.ezframework.jaloquent.model.Model;

/**
 * Jaloquent {@link Model} for the {@code ezbounty_payout_history} table.
 *
 * <p>Stores individual payout events. Primary key ({@code id}) = UUID generated at insert time.</p>
 *
 * <table>
 *   <caption>Column mapping</caption>
 *   <tr><th>Column</th><th>Type</th><th>Description</th></tr>
 *   <tr><td>{@code id}</td><td>VARCHAR(36) PK</td><td>Surrogate UUID key</td></tr>
 *   <tr><td>{@code player_uuid}</td><td>VARCHAR(36)</td><td>Killer player UUID</td></tr>
 *   <tr><td>{@code target_uuid}</td><td>VARCHAR(36)</td><td>Bounty-target player UUID</td></tr>
 *   <tr><td>{@code amount}</td><td>DOUBLE</td><td>Amount paid out</td></tr>
 *   <tr><td>{@code time}</td><td>BIGINT</td><td>Epoch-ms payout timestamp</td></tr>
 * </table>
 */
public class PayoutHistoryModel extends Model {

    public PayoutHistoryModel(String id) {
        super(id);
    }

    public String getPlayerUuid() {
        return getAs("player_uuid", String.class, "");
    }

    public void setPlayerUuid(String value) {
        set("player_uuid", value);
    }

    public String getTargetUuid() {
        return getAs("target_uuid", String.class, "");
    }

    public void setTargetUuid(String value) {
        set("target_uuid", value);
    }

    public double getAmount() {
        return getAs("amount", Double.class, 0.0);
    }

    public void setAmount(double value) {
        set("amount", value);
    }

    public long getTime() {
        return getAs("time", Long.class, 0L);
    }

    public void setTime(long value) {
        set("time", value);
    }
}
