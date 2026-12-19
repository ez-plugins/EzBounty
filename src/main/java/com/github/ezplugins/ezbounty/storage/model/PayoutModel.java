package com.github.ezplugins.ezbounty.storage.model;

import com.github.ezframework.jaloquent.model.Model;

/**
 * Jaloquent {@link Model} for the {@code ezbounty_payouts} table.
 *
 * <p>Tracks the running total earned per killer (player that claimed a bounty).
 * Primary key ({@code id}) = killer player UUID string.</p>
 *
 * <table>
 *   <caption>Column mapping</caption>
 *   <tr><th>Column</th><th>Type</th><th>Description</th></tr>
 *   <tr><td>{@code id}</td><td>VARCHAR(36) PK</td><td>Killer player UUID</td></tr>
 *   <tr><td>{@code total}</td><td>DOUBLE</td><td>Running total earned</td></tr>
 * </table>
 */
public class PayoutModel extends Model {

    public PayoutModel(String id) {
        super(id);
    }

    public double getTotal() {
        return getAs("total", Double.class, 0.0);
    }

    public void setTotal(double value) {
        set("total", value);
    }
}
