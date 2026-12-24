package de.militarymod.client;

import de.militarymod.economy.Shop;
import de.militarymod.network.ShopPayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The supply terminal: categories on the left, on the right what is for sale in the chosen one, one or five packs at a
 * click. The server holds the credits; every purchase is sent there.
 */
public class ShopScreen extends Screen {
	private static final int W = 390;
	private static final int H = 232;
	private static final int TABS_W = 84;
	private static final int ROW = 20;
	private static final int ROWS = 8;

	/** The category stays when the terminal is closed and opened again. */
	private static Shop.Category category = Shop.Category.AMMO;

	private ShopPayloads.State state;
	private int scroll;
	private int ticks;

	public ShopScreen(ShopPayloads.State state) {
		super(Component.translatable("screen.militarymod.shop"));
		this.state = state;
	}

	public void update(ShopPayloads.State next) {
		boolean same = next.balance() == state.balance() && next.free() == state.free();
		state = next;
		if (!same) {
			this.rebuildWidgets();
		}
	}

	private int left() {
		return (this.width - W) / 2;
	}

	private int top() {
		return (this.height - H) / 2;
	}

	/** The offers of the chosen category, by their number in the whole list. */
	private List<Integer> shown() {
		List<Integer> numbers = new ArrayList<>();
		List<Shop.Offer> offers = Shop.offers();
		for (int i = 0; i < offers.size(); i++) {
			if (offers.get(i).category() == category) {
				numbers.add(i);
			}
		}
		return numbers;
	}

	private void send(int action, int offer, int times) {
		ClientPlayNetworking.send(new ShopPayloads.Act(state.pos(), action, offer, times));
	}

	@Override
	public void tick() {
		if (++ticks % 20 == 0) {
			send(ShopPayloads.REFRESH, 0, 0);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		int l = left();
		int t = top();
		Shop.Category[] categories = Shop.Category.values();
		for (int i = 0; i < categories.length; i++) {
			Shop.Category each = categories[i];
			Button tab = this.addRenderableWidget(Button.builder(
				Component.translatable("screen.militarymod.shop.category." + each.key()), b -> {
					category = each;
					scroll = 0;
					this.rebuildWidgets();
				}).bounds(l + 6, t + 46 + i * 18, TABS_W, 16).build());
			tab.active = each != category;
		}
		List<Integer> numbers = shown();
		scroll = Math.max(0, Math.min(scroll, numbers.size() - ROWS));
		for (int i = 0; i < ROWS && scroll + i < numbers.size(); i++) {
			int number = numbers.get(scroll + i);
			int y = t + 46 + i * ROW;
			buy(number, 1, l + W - 60, y, state.free());
			buy(number, 5, l + W - 32, y, state.free());
		}
	}

	private void buy(int number, int times, int x, int y, boolean free) {
		Button button = this.addRenderableWidget(Button.builder(Component.literal(times + "×"),
			b -> send(ShopPayloads.BUY, number, times)).bounds(x, y, 26, 16).build());
		button.active = free || (long) Shop.offers().get(number).price() * times <= state.balance();
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int step = scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0;
		if (step == 0) {
			return false;
		}
		scroll += step;
		this.rebuildWidgets();
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int l = left();
		int t = top();
		int frame = 0xFFD0A840;
		g.fill(l, t, l + W, t + H, 0xE0101008);
		g.fill(l, t, l + W, t + 1, frame);
		g.fill(l, t + H - 1, l + W, t + H, frame);
		g.fill(l, t, l + 1, t + H, frame);
		g.fill(l + W - 1, t, l + W, t + H, frame);
		g.fill(l + TABS_W + 11, t + 44, l + TABS_W + 12, t + H - 6, 0x60D0A840);
		g.centeredText(this.font, this.title, l + W / 2, t + 7, 0xFFFFD060);

		text(g, Component.translatable("screen.militarymod.shop.balance", state.balance()), l + 8, t + 20, 0xFFFFFFFF);
		Component income = state.places() == 0 ? Component.translatable("screen.militarymod.shop.no_income")
			: Component.translatable("screen.militarymod.shop.income", state.perDay(), state.places(), (state.seconds() + 59) / 60);
		text(g, income, l + 8, t + 31, state.places() == 0 ? 0xFF9090A0 : 0xFF90E090);
		if (state.free()) {
			Component free = Component.translatable("screen.militarymod.shop.free");
			text(g, free, l + W - 8 - this.font.width(free), t + 20, 0xFF70D0FF);
		}

		List<Integer> numbers = shown();
		int x = l + TABS_W + 18;
		int hover = -1;
		for (int i = 0; i < ROWS && scroll + i < numbers.size(); i++) {
			Shop.Offer offer = Shop.offers().get(numbers.get(scroll + i));
			int y = t + 46 + i * ROW;
			g.item(offer.icon(), x, y);
			Component price = Component.translatable("screen.militarymod.shop.price", offer.price());
			int priceX = l + W - 66 - this.font.width(price);
			String name = offer.icon().getHoverName().getString();
			if (offer.count() > 1) {
				name = offer.count() + "× " + name;
			}
			int room = priceX - x - 26;
			if (this.font.width(name) > room) {
				name = this.font.plainSubstrByWidth(name, room - this.font.width("…")) + "…";
			}
			g.text(this.font, name, x + 20, y + 4, 0xFFE0E0E0, false);
			text(g, price, priceX, y + 4, state.free() || offer.price() <= state.balance() ? 0xFFFFD060 : 0xFFA06050);
			if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
				hover = numbers.get(scroll + i);
			}
		}
		if (numbers.size() > ROWS) {
			text(g, Component.translatable("screen.militarymod.units.scroll", scroll + 1, scroll + ROWS, numbers.size()), x,
				t + 46 + ROWS * ROW + 4, 0xFF9090A0);
		}
		super.extractRenderState(g, mouseX, mouseY, a);
		if (hover >= 0) {
			g.setTooltipForNextFrame(this.font, Shop.offers().get(hover).icon(), mouseX, mouseY);
		}
	}

	private void text(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
		g.text(this.font, text, x, y, color, false);
	}
}
