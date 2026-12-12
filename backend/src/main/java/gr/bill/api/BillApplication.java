package gr.bill.api;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/** WildFly discovers the resource classes under this shared path. */
@ApplicationPath("/api")
public class BillApplication extends Application {
}
