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
        deactivateLegacySample("Main Campus");
        deactivateLegacySample("North Campus");
        deactivateLegacySample("City Campus");

        seedCampus("SISTec-E");
        seedCampus("SISTec-R");
    }

    private void seedCampus(String name) {
        Location campus = locationRepository.findByNameAndTypeAndParentIsNull(name, LocationType.CAMPUS)
                .map(existing -> {
                    existing.setActive(true);
                    return existing;
                })
                .orElseGet(() -> locationRepository.save(new Location(name, LocationType.CAMPUS, null)));

        location("Pharmacy Block", LocationType.BUILDING, campus);
        location("Ground", LocationType.COMMON_AREA, campus);
        location("Swimming Pool", LocationType.COMMON_AREA, campus);
        location("Food Stall", LocationType.COMMON_AREA, campus);
        location("Football Ground", LocationType.COMMON_AREA, campus);
        location("Basketball Court", LocationType.COMMON_AREA, campus);
    }

    private Location location(String name, LocationType type, Location parent) {
        return locationRepository.findByNameAndTypeAndParentId(name, type, parent.getId())
                .map(existing -> {
                    existing.setActive(true);
                    return existing;
                })
                .orElseGet(() -> locationRepository.save(new Location(name, type, parent)));
    }

    private void deactivateLegacySample(String campusName) {
        locationRepository.findByNameAndTypeAndParentIsNull(campusName, LocationType.CAMPUS)
                .ifPresent(this::deactivateTree);
    }

    private void deactivateTree(Location location) {
        locationRepository.findByParentIdAndActiveTrue(location.getId()).forEach(this::deactivateTree);
        location.setActive(false);
    }
}