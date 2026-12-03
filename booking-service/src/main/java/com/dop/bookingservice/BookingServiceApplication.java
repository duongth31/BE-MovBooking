package com.dop.bookingservice;

import com.dop.grpc.cinema.v1.SeatReservationServiceGrpc;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.grpc.client.ImportGrpcClients;

@SpringBootApplication
@ConfigurationPropertiesScan
// Registers a blocking stub bean for the "cinema" channel
// (address: spring.grpc.client.channel.cinema.target).
@ImportGrpcClients(target = "cinema",
        types = SeatReservationServiceGrpc.SeatReservationServiceBlockingStub.class)
public class BookingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BookingServiceApplication.class, args);
    }

}
