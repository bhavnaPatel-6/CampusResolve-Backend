package com.campusResolve.seed;

import com.campusResolve.entity.Location;
import com.campusResolve.enums.LocationType;
import com.campusResolve.repository.LocationRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class LocationSeeder implements CommandLineRunner {

    private final LocationRepository locationRepository;

    public LocationSeeder(LocationRepository locationRepository) {
        this.locationRepository = locationRepository;
    }

    @Override
    public void run(String... args) {
        if (locationRepository.count() > 0) {
            return; // already seeded
        }

        // ---- Main Campus ----
        Location main = loc("Main Campus", LocationType.CAMPUS, null);

        Location eng = loc("Engineering Block", LocationType.BUILDING, main);
        loc("Floor 1", LocationType.FLOOR, eng);
        Location engF2 = loc("Floor 2", LocationType.FLOOR, eng);
        loc("Classroom 204", LocationType.ROOM, engF2);
        loc("Lab 3", LocationType.ROOM, engF2);

        Location girls = loc("Girls Hostel", LocationType.HOSTEL, main);
        Location girlsF3 = loc("Floor 3", LocationType.FLOOR, girls);
        loc("Room 301", LocationType.ROOM, girlsF3);
        loc("Common Washroom", LocationType.COMMON_AREA, girlsF3);

        Location blockB = loc("Hostel Block B", LocationType.HOSTEL, main);
        Location blockBF2 = loc("Floor 2", LocationType.FLOOR, blockB);
        loc("Room 205", LocationType.ROOM, blockBF2);
        loc("Common Washroom", LocationType.COMMON_AREA, blockBF2);

        Location library = loc("Central Library", LocationType.BUILDING, main);
        Location libraryF1 = loc("Floor 1", LocationType.FLOOR, library);
        loc("Reading Room", LocationType.COMMON_AREA, libraryF1);

        // ---- North Campus ----
        Location north = loc("North Campus", LocationType.CAMPUS, null);

        Location science = loc("Science Block", LocationType.BUILDING, north);
        Location scienceF1 = loc("Floor 1", LocationType.FLOOR, science);
        loc("Lab 1", LocationType.ROOM, scienceF1);

        Location hostelA = loc("Hostel Block A", LocationType.HOSTEL, north);
        Location hostelAF1 = loc("Floor 1", LocationType.FLOOR, hostelA);
        loc("Room 101", LocationType.ROOM, hostelAF1);

        // ---- City Campus ----
        Location city = loc("City Campus", LocationType.CAMPUS, null);

        Location admin = loc("Admin Block", LocationType.BUILDING, city);
        Location adminGf = loc("Ground Floor", LocationType.FLOOR, admin);
        loc("Accounts Office", LocationType.ROOM, adminGf);

        Location mgmt = loc("Management Block", LocationType.BUILDING, city);
        Location mgmtF2 = loc("Floor 2", LocationType.FLOOR, mgmt);
        loc("Classroom 201", LocationType.ROOM, mgmtF2);
    }

    private Location loc(String name, LocationType type, Location parent) {
        return locationRepository.save(new Location(name, type, parent));
    }
}