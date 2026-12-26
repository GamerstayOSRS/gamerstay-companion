package com.ironassistant.model;

import java.util.ArrayList;
import java.util.List;

public class ContainerSnapshot
{
    public String container;
    public String capturedAtUtc;
    public List<ItemStackSnapshot> items = new ArrayList<>();

    public ContainerSnapshot()
    {
    }

    public ContainerSnapshot(String container, String capturedAtUtc)
    {
        this.container = container;
        this.capturedAtUtc = capturedAtUtc;
    }
}
