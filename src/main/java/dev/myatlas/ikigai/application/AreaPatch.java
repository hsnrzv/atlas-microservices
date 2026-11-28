package dev.myatlas.ikigai.application;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.myatlas.shared.web.MergePatch;

/** {@code PATCH /ikigai/areas/{areaKey}} (merge patch); {@code label: null} or {@code colorToken: null} resets. */
@Schema(name = "IkigaiAreaPatch")
public class AreaPatch extends MergePatch {

	@Size(min = 1, max = 60)
	@Pattern(regexp = "(?s).*\\S.*")
	@Schema(nullable = true, maxLength = 60, example = "Career")
	private String label;

	@Pattern(regexp = "[a-z][a-z0-9-]{0,39}")
	@Schema(nullable = true, example = "area-career")
	private String colorToken;

	@Min(0)
	@Max(999)
	private Integer sortOrder;

	private Boolean hidden;

	private Boolean focused;

	public String getLabel() {
		return label;
	}

	public void setLabel(String label) {
		mark("label");
		this.label = label;
	}

	public String getColorToken() {
		return colorToken;
	}

	public void setColorToken(String colorToken) {
		mark("colorToken");
		this.colorToken = colorToken;
	}

	public Integer getSortOrder() {
		return sortOrder;
	}

	public void setSortOrder(Integer sortOrder) {
		mark("sortOrder");
		this.sortOrder = sortOrder;
	}

	public Boolean getHidden() {
		return hidden;
	}

	public void setHidden(Boolean hidden) {
		mark("hidden");
		this.hidden = hidden;
	}

	public Boolean getFocused() {
		return focused;
	}

	public void setFocused(Boolean focused) {
		mark("focused");
		this.focused = focused;
	}

}
