package dev.myatlas.ikigai.api;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.ikigai.IkigaiArea;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.ikigai.application.AreaPatch;
import dev.myatlas.ikigai.application.IkigaiService;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/ikigai/areas")
@Tag(name = "Ikigai")
class IkigaiController {

	private final IkigaiService ikigai;

	private final CurrentOwner currentOwner;

	IkigaiController(IkigaiService ikigai, CurrentOwner currentOwner) {
		this.ikigai = ikigai;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listIkigaiAreas", summary = "The seven Life Dimensions with the owner's settings")
	List<IkigaiArea> list() {
		return ikigai.areas(currentOwner.get());
	}

	@PatchMapping(path = "/{areaKey}", consumes = { "application/merge-patch+json", "application/json" })
	@Operation(operationId = "patchIkigaiArea", summary = "Rename, recolour, reorder, hide or focus a Life Dimension")
	ResponseEntity<IkigaiArea> patch(@PathVariable IkigaiAreaKey areaKey,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody AreaPatch patch) {
		IkigaiArea area = ikigai.patch(currentOwner.get(), areaKey, ifMatch, patch);
		return ResponseEntity.ok().header(HttpHeaders.ETAG, ETags.of(area.version())).body(area);
	}

}
