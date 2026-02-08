package fit.hutech.giuaky_buithanhthien_3028.controllers;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import fit.hutech.giuaky_buithanhthien_3028.model.CreateMomoRequest;
import fit.hutech.giuaky_buithanhthien_3028.model.CreateMomoResponse;

@FeignClient(name = "momo-api", url = "${momo.end-point}")
public interface MomoApiClient {
    @PostMapping("/create")
    CreateMomoResponse createMomoQR(@RequestBody CreateMomoRequest createMomoRequest);
}
