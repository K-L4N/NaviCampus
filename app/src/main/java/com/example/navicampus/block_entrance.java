package com.example.navicampus;

import com.google.android.gms.maps.model.LatLng;

public class block_entrance { //Creates a class for the block entrances

    //Variable for the block entrance
    private final String entrance_id;
    private final String block_name;
    private final String entrance_label;
    private final LatLng entrance_location;

    public block_entrance( //Establishes the attributes of a block entrance object
            String entrance_id,
            String block_name,
            String entrance_label,
            LatLng entrance_location
    ) {
        this.entrance_id = entrance_id;
        this.block_name = block_name;
        this.entrance_label = entrance_label;
        this.entrance_location = entrance_location;
    }

    //Stores the data received from other java files into the object
    public String get_entrance_id() { return entrance_id; }

    public String get_block_name() { return block_name; }

    public String get_entrance_label() { return entrance_label; }

    public LatLng get_entrance_location() { return entrance_location; }
}

