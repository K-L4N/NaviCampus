package com.example.navicampus;

public class room { //Creates a class for the rooms

    //Variable for the block entrance
    private final int room_id;
    private final String room_code;
    private final String room_name;
    private final String block_name;
    private final int floor;

    public room( //Establishes the attributes of a room object
            int room_id,
            String room_code,
            String room_name,
            String block_name,
            int floor
    ) {
        this.room_id = room_id;
        this.room_code = room_code;
        this.room_name = room_name;
        this.block_name = block_name;
        this.floor = floor;
    }

    //Stores the data received from other java files into the object
    public int get_room_id() { return room_id; }
    public String get_room_code() { return room_code; }
    public String get_room_name() { return room_name; }
    public String get_block_name() { return block_name; }
    public int get_floor() { return floor; }

    @Override
    public String toString() {
        return room_name + " (" + block_name + ")"; //Combines the room name with the block name ready to be displayed in the type-to-filter boxes.
    }
}