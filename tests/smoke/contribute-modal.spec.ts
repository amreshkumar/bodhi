import { expect, type Page, test } from "@playwright/test";
import { executeCommand, openCommandPalette } from "./helpers";

interface ContributionAction {
	activation: "Enter" | "Space";
	label: string;
	url: string;
}

const CONTRIBUTION_ACTIONS: ContributionAction[] = [
	{
		activation: "Enter",
		label: "Open PRs",
		url: "https://github.com/amreshkumar/bodhi/pulls",
	},
	{
		activation: "Space",
		label: "Open Guide",
		url: "https://github.com/amreshkumar/bodhi/blob/main/CONTRIBUTING.md",
	},
	{
		activation: "Enter",
		label: "Open Issues",
		url: "https://github.com/amreshkumar/bodhi/issues",
	},
];

async function expectOpenedUrl(page: Page, url: string): Promise<void> {
	await expect
		.poll(async () =>
			page.evaluate(
				() =>
					(window as typeof window & { __tolariaOpenedUrls: string[] })
						.__tolariaOpenedUrls,
			),
		)
		.toContain(url);
}

test.describe("Contribute modal", () => {
	test.beforeEach(async ({ page }) => {
		await page.addInitScript(() => {
			const openedUrls: string[] = [];
			Object.defineProperty(window, "__tolariaOpenedUrls", {
				configurable: true,
				value: openedUrls,
			});
			window.open = ((url?: string | URL | undefined) => {
				openedUrls.push(String(url ?? ""));
				return null;
			}) as typeof window.open;

			const copiedBundles: string[] = [];
			Object.defineProperty(window, "__tolariaCopiedBundles", {
				configurable: true,
				value: copiedBundles,
			});
			Object.defineProperty(navigator, "clipboard", {
				configurable: true,
				value: {
					writeText: async (text: string) => {
						copiedBundles.push(text);
					},
				},
			});
		});

		await page.goto("/", { waitUntil: "domcontentloaded" });
		await expect(page.locator('[data-testid="sidebar-top-nav"]')).toBeVisible({
			timeout: 10_000,
		});
	});

	test("Cmd+K opens Contribute, keyboard actions work, and Escape restores the opener @smoke", async ({
		page,
	}) => {
		await openCommandPalette(page);
		await executeCommand(page, "Contribute");

		await expect(page.getByTestId("feedback-dialog")).toBeVisible();
		await expect(
			page.getByRole("heading", { name: "Contribute to Bodhi" }),
		).toBeVisible();
		await expect(
			page.getByRole("button", { name: "Open PRs" }),
		).toBeFocused();

		for (const [index, action] of CONTRIBUTION_ACTIONS.entries()) {
			if (index > 0) await page.keyboard.press("Tab");
			await expect(
				page.getByRole("button", { name: action.label }),
			).toBeFocused();
			await page.keyboard.press(action.activation);
			await expectOpenedUrl(page, action.url);
		}

		await page.keyboard.press("Tab");
		await expect(
			page.getByRole("button", { name: "Copy Diagnostics" }),
		).toBeFocused();
		await page.keyboard.press("Space");
		await expect
			.poll(async () =>
				page.evaluate(
					() =>
						(window as typeof window & { __tolariaCopiedBundles: string[] })
							.__tolariaCopiedBundles.length,
				),
			)
			.toBe(1);

		await page.keyboard.press("Escape");
		await expect(page.getByTestId("feedback-dialog")).not.toBeVisible();
		await expect(
			page.locator('input[placeholder="Type a command..."]'),
		).toBeVisible();
		await expect(
			page.locator('input[placeholder="Type a command..."]'),
		).toBeFocused();
	});
});
