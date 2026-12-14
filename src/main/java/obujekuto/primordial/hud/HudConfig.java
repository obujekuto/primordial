package obujekuto.primordial.hud;

public record HudConfig(BannerMode bannerMode, boolean sidebarDefault) {
	public enum BannerMode {
		TITLE, ACTIONBAR, OFF
	}
}
