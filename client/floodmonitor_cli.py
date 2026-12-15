"""CLI for the Flood Monitor gRPC API. Generate the *_pb2 modules as documented in README."""
import argparse
import asyncio
from datetime import datetime, timezone
import grpc
import flood_monitor_pb2 as pb
import flood_monitor_pb2_grpc as rpc

def show_station(s):
    status = pb.StationStatus.Name(s.status)
    warning = pb.WarningLevel.Name(s.warning_level)
    print(f"{s.id} | {s.name} | river={s.river or '-'} | active={s.is_active} | level={s.water_level:.2f} m | "
          f"flow={s.flow_rate:.2f} m³/s | rain={s.precipitation:.1f} mm/h | battery={s.battery_level:.1f}% | "
          f"status={status} | warning={warning}")

def show_measurement(m):
    stamp = datetime.fromtimestamp(m.timestamp.seconds + m.timestamp.nanos / 1e9, timezone.utc).isoformat()
    status = pb.StationStatus.Name(m.status)
    warning = pb.WarningLevel.Name(m.warning_level)
    print(f"{m.station_id} | {stamp} | {m.water_level:.2f} m | {m.discharge:.2f} m³/s | "
          f"rain={m.precipitation:.1f} mm/h | battery={m.battery_level:.1f}% | {status} | {warning}")

async def main():
    p = argparse.ArgumentParser(description="Flood Monitor gRPC client")
    p.add_argument("command", choices=["stations", "station", "latest", "history", "alerts", "subscribe"])
    p.add_argument("station_id", nargs="?"); p.add_argument("--river"); p.add_argument("--active", choices=["true", "false"])
    p.add_argument("--level", choices=["NORMAL", "WARNING", "CRITICAL", "UNKNOWN"])
    p.add_argument("--from", dest="start"); p.add_argument("--to", dest="end"); p.add_argument("--limit", type=int)
    p.add_argument("--target", default="localhost:9090"); p.add_argument("--timeout", type=float, default=10)
    a = p.parse_args(); channel = grpc.aio.insecure_channel(a.target); async_stub = rpc.FloodMonitorServiceStub(channel)
    # Share a sync channel for all unary calls; asyncio channel is only used for streaming.
    sync_channel = grpc.insecure_channel(a.target); stub = rpc.FloodMonitorServiceStub(sync_channel)
    level = getattr(pb, a.level, pb.WARNING_LEVEL_UNSPECIFIED) if a.level else pb.WARNING_LEVEL_UNSPECIFIED
    try:
        if a.command == "stations":
            req = pb.ListStationsRequest()
            if a.river is not None: req.river = a.river
            if a.active is not None: req.is_active = a.active == "true"
            if a.level: req.warning_level = level
            for s in stub.ListStations(req, timeout=a.timeout).stations: show_station(s)
        elif a.command == "station": show_station(stub.GetStation(pb.GetStationRequest(station_id=a.station_id or ""), timeout=a.timeout))
        elif a.command == "latest": show_measurement(stub.GetLatestMeasurement(pb.GetLatestMeasurementRequest(station_id=a.station_id or ""), timeout=a.timeout))
        elif a.command == "history":
            req = pb.ListMeasurementsRequest(station_id=a.station_id or "")
            if a.start: getattr(req, "from").FromDatetime(datetime.fromisoformat(a.start.replace("Z", "+00:00")))
            if a.end: req.to.FromDatetime(datetime.fromisoformat(a.end.replace("Z", "+00:00")))
            if a.limit is not None: req.limit = a.limit
            if a.level: req.warning_level = level
            for m in stub.ListMeasurements(req, timeout=a.timeout).measurements: show_measurement(m)
        elif a.command == "alerts":
            req = pb.ListAlertsRequest()
            if a.river is not None: req.river = a.river
            if a.level: req.warning_level = level
            for s in stub.ListAlerts(req, timeout=a.timeout).stations: show_station(s)
        else:
            if not a.station_id: p.error("subscribe benötigt station_id")
            req = pb.SubscribeMeasurementsRequest(station_id=a.station_id)
            if a.level: req.warning_level = level
            call = async_stub.SubscribeMeasurements(req)
            print("Abonniert. Mit Ctrl+C beenden.")
            try:
                async for m in call: show_measurement(m)
            except asyncio.CancelledError: call.cancel(); raise
    except grpc.RpcError as e:
        print(f"gRPC-Fehler {e.code().name}: {e.details()}")
    finally:
        sync_channel.close(); await channel.close()

if __name__ == "__main__":
    try: asyncio.run(main())
    except KeyboardInterrupt: pass
