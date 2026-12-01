package com.truckingsystem.pojo;

import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.Trailer;
import com.truckingsystem.entity.Truck;

import java.util.List;

public record CompanyFleetResponse(
        Company company,
        List<Driver> drivers,
        List<Truck> trucks,
        List<Trailer> trailers) {
}
