package com.example.floodmonitor.grpc;

import com.example.floodmonitor.grpc.proto.*;
import com.example.floodmonitor.repository.StationRepository;
import com.example.floodmonitor.service.SimulationService;
import io.grpc.*;
import io.grpc.stub.StreamObserver;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class FloodMonitorGrpcService extends FloodMonitorServiceGrpc.FloodMonitorServiceImplBase {
    private final SimulationService service; private final StationRepository stations;
    public FloodMonitorGrpcService(SimulationService service, StationRepository stations) { this.service=service; this.stations=stations; }
    private RuntimeException map(RuntimeException e) {
        if (e instanceof StatusRuntimeException) return e;
        if (e instanceof com.example.floodmonitor.error.ApiException a) {
            Status s = a.getStatus().value() == 404 ? Status.NOT_FOUND : Status.INVALID_ARGUMENT;
            return s.withDescription(a.getMessage()).asRuntimeException();
        }
        return Status.INTERNAL.withDescription("Unerwarteter Serverfehler").asRuntimeException();
    }
    private <T> void unary(StreamObserver<T> o, java.util.function.Supplier<T> action) { try { o.onNext(action.get()); o.onCompleted(); } catch (RuntimeException e) { o.onError(map(e)); } }
    private void requireId(String id) { if (id == null || id.isBlank()) throw Status.INVALID_ARGUMENT.withDescription("station_id ist erforderlich").asRuntimeException(); }
    private String filter(WarningLevel w) { return w == null || w == WarningLevel.WARNING_LEVEL_UNSPECIFIED ? null : w.name(); }
    @Override public void listStations(ListStationsRequest r, StreamObserver<ListStationsResponse> o) { unary(o, () -> {
        Boolean active = r.hasIsActive() ? r.getIsActive() : null;
        String river = r.hasRiver() ? r.getRiver() : null;
        return ListStationsResponse.newBuilder().addAllStations(service.listStations(river, active, r.hasWarningLevel() ? filter(r.getWarningLevel()) : null).stream().map(GrpcMapper::station).toList()).build(); }); }
    @Override public void getStation(GetStationRequest r, StreamObserver<Station> o) { unary(o, () -> { requireId(r.getStationId()); return GrpcMapper.station(service.getStationById(r.getStationId())); }); }
    @Override public void getLatestMeasurement(GetLatestMeasurementRequest r, StreamObserver<Measurement> o) { unary(o, () -> { requireId(r.getStationId()); return GrpcMapper.measurement(r.getStationId(), service.getLatestMeasurement(r.getStationId()), stations); }); }
    @Override public void listMeasurements(ListMeasurementsRequest r, StreamObserver<ListMeasurementsResponse> o) { unary(o, () -> {
        requireId(r.getStationId()); int limit = r.hasLimit() ? r.getLimit() : 100;
        if (r.hasLimit() && (limit < 1 || limit > 1000)) throw Status.INVALID_ARGUMENT.withDescription("limit muss zwischen 1 und 1000 liegen").asRuntimeException();
        String from = r.hasFrom() ? Instant.ofEpochSecond(r.getFrom().getSeconds(), r.getFrom().getNanos()).toString() : null;
        String to = r.hasTo() ? Instant.ofEpochSecond(r.getTo().getSeconds(), r.getTo().getNanos()).toString() : null;
        return ListMeasurementsResponse.newBuilder().addAllMeasurements(service.getMeasurements(r.getStationId(), from, to, limit, r.hasWarningLevel() ? filter(r.getWarningLevel()) : null).stream().map(m -> GrpcMapper.measurement(r.getStationId(),m,stations)).toList()).build(); }); }
    @Override public void listAlerts(ListAlertsRequest r, StreamObserver<ListAlertsResponse> o) { unary(o, () -> ListAlertsResponse.newBuilder().addAllStations(service.listAlerts(r.hasWarningLevel() ? filter(r.getWarningLevel()) : null, r.hasRiver() ? r.getRiver() : null).stream().map(GrpcMapper::station).toList()).build()); }
    @Override public void subscribeMeasurements(SubscribeMeasurementsRequest r, StreamObserver<Measurement> out) {
        try { requireId(r.getStationId()); service.getStationById(r.getStationId()); } catch (RuntimeException e) { out.onError(map(e)); return; }
        AtomicBoolean closed = new AtomicBoolean(); Object lock = new Object(); String wanted = r.hasWarningLevel() ? filter(r.getWarningLevel()) : null;
        java.util.concurrent.atomic.AtomicReference<java.util.function.BiConsumer<String, com.example.floodmonitor.model.Measurement>> reference = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.BiConsumer<String, com.example.floodmonitor.model.Measurement> listener = (id,m) -> {
            if (!id.equals(r.getStationId()) || closed.get() || (wanted != null && !wanted.equals(m.getWarnLevel()))) return;
            synchronized(lock) { if (!closed.get()) try { out.onNext(GrpcMapper.measurement(id,m,stations)); } catch (RuntimeException ex) { closed.set(true); service.removeMeasurementListener(reference.get()); } }
        };
        reference.set(listener);
        service.addMeasurementListener(listener);
        Runnable cleanup = () -> { synchronized(lock) { if (closed.compareAndSet(false,true)) service.removeMeasurementListener(listener); } };
        Context.current().addListener(c -> cleanup.run(), Runnable::run);
        // Client cancellation and deadline remove the listener; no history is replayed.
    }
}
