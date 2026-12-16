package dev.myatlas.dashboard.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.dashboard.application.ConnectionView;
import dev.myatlas.dashboard.application.ConnectionsService;
import dev.myatlas.shared.CurrentOwner;

/** The Connections read model (API-CONTRACT §9.7b, FQ-15). */
@RestController
@Tag(name = "Connections")
class ConnectionsController {

	private final ConnectionsService connections;

	private final CurrentOwner currentOwner;

	ConnectionsController(ConnectionsService connections, CurrentOwner currentOwner) {
		this.connections = connections;
		this.currentOwner = currentOwner;
	}

	@GetMapping("/api/v1/connections")
	@Operation(operationId = "getConnections",
			summary = "Relationships between the owner's goals and Life Dimensions, unpaginated (FQ-15)")
	List<ConnectionView> connections() {
		return connections.connections(currentOwner.get());
	}

}
