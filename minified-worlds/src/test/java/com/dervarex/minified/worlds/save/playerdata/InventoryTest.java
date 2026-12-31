package com.dervarex.minified.worlds.save.playerdata;

import com.dervarex.minified.utils.nbt.tag.NbtCompound;
import com.dervarex.minified.utils.nbt.tag.NbtList;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InventoryTest {

    @Test
    void readsIdCountAndSlot() {
        NbtCompound entry = new NbtCompound();
        entry.setString("id", "minecraft:diamond_sword");
        entry.setInt("count", 1);
        entry.setByte("Slot", (byte) 0);
        NbtList list = new NbtList((byte) 10);
        list.add(entry);

        Inventory inventory = Inventory.fromNbtList(list);

        assertEquals(1, inventory.getItems().length);
        assertEquals("minecraft:diamond_sword", inventory.getItems()[0].id);
        assertEquals(1, inventory.getItems()[0].count);
        assertEquals((byte) 0, inventory.getItems()[0].slot);
    }

    @Test
    void survivesSavingAndLoading() {
        Inventory original = new Inventory();
        Inventory.InventoryItem item = new Inventory.InventoryItem();
        item.id = "minecraft:stone";
        item.count = 64;
        item.slot = 9;
        original.setItems(new Inventory.InventoryItem[]{item});

        Inventory parsed = Inventory.fromNbtList(original.toNbtList());

        assertEquals(1, parsed.getItems().length);
        assertEquals("minecraft:stone", parsed.getItems()[0].id);
        assertEquals(64, parsed.getItems()[0].count);
        assertEquals((byte) 9, parsed.getItems()[0].slot);
    }

    @Test
    void emptyInventoryAndAttributesWriteEmptyLists() {
        assertEquals(0, new Inventory().toNbtList().size());
        assertEquals(0, new Attributes().toNbtList().size());
    }
}
