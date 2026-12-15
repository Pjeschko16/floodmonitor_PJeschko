package com.example.floodmonitor.grpc;

import com.example.floodmonitor.repository.StationRepository;
import com.google.protobuf.Timestamp;
import java.time.*;

final class GrpcMapper {
    private GrpcMapper() {}
    static Timestamp time(String value) {
        try { Instant i; try { i = OffsetDateTime.parse(value).toInstant(); } catch (Exception e) { i = LocalDateTime.parse(value).toInstant(ZoneOffset.UTC); }
            return Timestamp.newBuilder().setSeconds(i.getEpochSecond()).setNanos(i.getNano()).build();
        } catch (Exception e) { return Timestamp.getDefaultInstance(); }
    }
    static String level(String v) { return v == null ? "" : v; }
    static com.example.floodmonitor.grpc.proto.WarningLevel warning(String value) {
        try { return com.example.floodmonitor.grpc.proto.WarningLevel.valueOf(value.toUpperCase()); } catch (Exception e) { return com.example.floodmonitor.grpc.proto.WarningLevel.UNKNOWN; }
    }
    static com.example.floodmonitor.grpc.proto.StationStatus status(String v) {
        if ("ACTIVE".equalsIgnoreCase(v) || "ONLINE".equalsIgnoreCase(v)) return com.example.floodmonitor.grpc.proto.StationStatus.ONLINE;
        if ("MAINTENANCE".equalsIgnoreCase(v)) return com.example.floodmonitor.grpc.proto.StationStatus.MAINTENANCE;
        return com.example.floodmonitor.grpc.proto.StationStatus.OFFLINE;
    }
    static com.example.floodmonitor.grpc.proto.Station station(com.example.floodmonitor.model.Station s) {
        return com.example.floodmonitor.grpc.proto.Station.newBuilder().setId(s.getId()).setName(s.getStationName()).setRiver(s.getRiver() == null ? "" : s.getRiver())
                .setIsActive(s.isActiv()).setWaterLevel(s.getWaterLevel()).setFlowRate(s.getFlowRate()).setPrecipitation(s.getPrecipitationRate())
                .setBatteryLevel(s.getBatteryLevel()).setStatus(status(s.getStatus())).setWarningLevel(warning(s.getWarnLevel()))
                .setTimestamp(time(s.getTimestamp())).setWarningThreshold(3.0).setCriticalThreshold(4.2).build();
    }
    static com.example.floodmonitor.grpc.proto.Measurement measurement(String id, com.example.floodmonitor.model.Measurement m, StationRepository stations) {
        com.example.floodmonitor.model.Station s = stations.findById(id).orElse(null);
        return com.example.floodmonitor.grpc.proto.Measurement.newBuilder().setStationId(id).setTimestamp(time(m.getTimestamp())).setWaterLevel(m.getWaterLevel())
                .setDischarge(m.getFlowRate()).setPrecipitation(m.getPrecipitationRate()).setBatteryLevel(s == null ? 0 : s.getBatteryLevel())
                .setStatus(s == null ? com.example.floodmonitor.grpc.proto.StationStatus.OFFLINE : status(s.getStatus()))
                .setWarningLevel(warning(m.getWarnLevel())).build();
    }
}
