package com.example.floodmonitor;

import com.example.floodmonitor.grpc.FloodMonitorGrpcService;
import com.example.floodmonitor.grpc.proto.*;
import com.example.floodmonitor.repository.MeasurementRepository;
import com.example.floodmonitor.repository.StationRepository;
import com.example.floodmonitor.service.SimulationService;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodMonitorGrpcIntegrationTests {
    private Server server;
    private ManagedChannel channel;
    private FloodMonitorServiceGrpc.FloodMonitorServiceBlockingStub stub;

    @BeforeEach void start() throws Exception {
        StationRepository stations = new StationRepository();
        SimulationService business = new SimulationService(stations, new MeasurementRepository());
        String name = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(name).directExecutor().addService(new FloodMonitorGrpcService(business, stations)).build().start();
        channel = InProcessChannelBuilder.forName(name).directExecutor().build();
        stub = FloodMonitorServiceGrpc.newBlockingStub(channel);
    }
    @AfterEach void stop() { if (channel != null) channel.shutdownNow(); if (server != null) server.shutdownNow(); }

    @Test void listsSeededStationsAndDistinguishesFalseFilterFromOmission() {
        assertEquals(5, stub.listStations(ListStationsRequest.getDefaultInstance()).getStationsCount());
        ListStationsRequest inactive = ListStationsRequest.newBuilder().setIsActive(false).build();
        assertEquals(0, stub.listStations(inactive).getStationsCount());
    }
    @Test void getsExistingStationAndReturnsNotFoundForUnknownId() {
        assertEquals("1", stub.getStation(GetStationRequest.newBuilder().setStationId("1").build()).getId());
        StatusRuntimeException error = assertThrows(StatusRuntimeException.class,
                () -> stub.getStation(GetStationRequest.newBuilder().setStationId("missing").build()));
        assertEquals(Status.Code.NOT_FOUND, error.getStatus().getCode());
    }
    @Test void retrievesLatestMeasurementWithMappedTimestampAndWarning() {
        Measurement m = stub.getLatestMeasurement(GetLatestMeasurementRequest.newBuilder().setStationId("1").build());
        assertEquals("1", m.getStationId());
        assertTrue(m.hasTimestamp());
        assertNotEquals(WarningLevel.WARNING_LEVEL_UNSPECIFIED, m.getWarningLevel());
    }
}
