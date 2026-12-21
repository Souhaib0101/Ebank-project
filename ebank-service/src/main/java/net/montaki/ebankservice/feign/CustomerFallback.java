package net.montaki.ebankservice.feign;

import net.montaki.ebankservice.model.Customer;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
class CustomerFallback implements FallbackFactory<CustomerRestClient> {
    @Override
    public CustomerRestClient create(Throwable cause) {
        return id -> new Customer(id, "Not available", "Not available");
    }
}
