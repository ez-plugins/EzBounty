package com.github.ezplugins.ezbounty.storage.model;

import com.github.ezframework.jaloquent.model.Model;

/**
 * Jaloquent {@link Model} for the {@code ezbounty_contributors} table.
 *
 * <p>Primary key ({@code id}) = UUID string generated at insert time. A unique constraint on
 * {@code (target_uuid, contributor_uuid)} enforces uniqueness at the database level.</p>
 *
 * <table>
 *   <caption>Column mapping</caption>
 *   <tr><th>Column</th><th>Type</th><th>Description</th></tr>
 *   <tr><td>{@code id}</td><td>VARCHAR(36) PK</td><td>Surrogate UUID key</td></tr>
 *   <tr><td>{@code target_uuid}</td><td>VARCHAR(36)</td><td>Bounty-target player UUID</td></tr>
 *   <tr><td>{@code contributor_uuid}</td><td>VARCHAR(36)</td><td>Contributing player UUID</td></tr>
 *   <tr><td>{@code amount}</td><td>DOUBLE</td><td>Contributed amount</td></tr>
 * </table>
 */
public class ContributorModel extends Model {

    public ContributorModel(String id) {
        super(id);
    }

    public String getTargetUuid() {
        return getAs("target_uuid", String.class, "");
    }

    public void setTargetUuid(String value) {
        set("target_uuid", value);
    }

    public String getContributorUuid() {
        return getAs("contributor_uuid", String.class, "");
    }

    public void setContributorUuid(String value) {
        set("contributor_uuid", value);
    }

    public double getAmount() {
        return getAs("amount", Double.class, 0.0);
    }

    public void setAmount(double value) {
        set("amount", value);
    }
}
