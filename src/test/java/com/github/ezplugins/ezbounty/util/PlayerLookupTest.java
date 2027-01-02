package com.github.ezplugins.ezbounty.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerLookupTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void findsPlayersWhoHavePlayedAndNobodyElse() {
        PlayerMock alice = server.addPlayer("Alice");
        alice.disconnect();
        PlayerLookup lookup = new PlayerLookup();
        lookup.index();

        assertEquals(alice.getUniqueId(), lookup.find("alice").orElseThrow().getUniqueId());
        assertTrue(lookup.find("Nobody").isEmpty());
    }
}
