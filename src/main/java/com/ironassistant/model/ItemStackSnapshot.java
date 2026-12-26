package com.ironassistant.model;

public class ItemStackSnapshot
{
    public int slot;
    public int id;
    public String name;
    public int quantity;
    public transient boolean noted;

    public ItemStackSnapshot()
    {
    }

    public ItemStackSnapshot(int slot, int id, String name, int quantity)
    {
        this.slot = slot;
        this.id = id;
        this.name = name;
        this.quantity = quantity;
    }
}
