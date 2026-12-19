package com.github.ezplugins.ezbounty.storage.model;

import com.github.ezframework.jaloquent.model.Model;

/**
 * Jaloquent {@link Model} for the {@code ezbounty_bounties} table.
 *
 * <p>Primary key ({@code id}) = target player UUID string.</p>
 *
 * <table>
 *   <caption>Column mapping</caption>
 *   <tr><th>Column</th><th>Type</th><th>Description</th></tr>
 *   <tr><td>{@code id}</td><td>VARCHAR(36) PK</td><td>Target player UUID</td></tr>
 *   <tr><td>{@code created_time}</td><td>BIGINT</td><td>Epoch-ms creation timestamp</td></tr>
 *   <tr><td>{@code expiry_time}</td><td>BIGINT</td><td>Epoch-ms expiry timestamp; 0 = never</td></tr>
 * </table>
 */
public class BountyModel extends Model {

    public BountyModel(String id) {
        super(id);
    }

    public long getCreatedTime() {
        return getAs("created_time", Long.class, 0L);
    }

    public void setCreatedTime(long value) {
        set("created_time", value);
    }

    public long getExpiryTime() {
        return getAs("expiry_time", Long.class, 0L);
    }

    public void setExpiryTime(long value) {
        set("expiry_time", value);
    }
}
