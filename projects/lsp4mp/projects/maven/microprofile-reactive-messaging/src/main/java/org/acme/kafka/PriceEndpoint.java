package org.acme.kafka;

import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.QueryParam;

@Path("/prices")
public class PriceEndpoint {

    @GET
    public String getPrice(@QueryParam("currency") @DefaultValue("") String currency) {
        return "price in " + currency;
    }
}
