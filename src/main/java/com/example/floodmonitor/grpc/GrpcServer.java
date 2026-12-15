package com.example.floodmonitor.grpc;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.io.IOException;

@Configuration
public class GrpcServer {
    @Bean(name = "grpcTransportServer", destroyMethod = "shutdownNow")
    Server grpcTransportServer(FloodMonitorGrpcService service, @Value("${grpc.server.port:9090}") int port) throws IOException {
        Server server = NettyServerBuilder.forPort(port).addService(service).build();
        server.start();
        return server;
    }
}
