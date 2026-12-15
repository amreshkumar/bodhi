import {
	Bug,
	GitPullRequest,
	Lightbulb,
} from "@phosphor-icons/react";
import type { TranslationKey } from "../lib/i18n";

export const TOLARIA_DOCS_URL = "https://amreshkumar.github.io/bodhi-releases/";
export const TOLARIA_FIRST_LAUNCH_DOCS_URL = `${TOLARIA_DOCS_URL}start/first-launch`;
export const TOLARIA_GITHUB_CONTRIBUTING_URL =
	"https://github.com/amreshkumar/bodhi/blob/main/CONTRIBUTING.md";
export const TOLARIA_GITHUB_ISSUES_URL =
	"https://github.com/amreshkumar/bodhi/issues";
export const TOLARIA_GITHUB_PULL_REQUESTS_URL =
	"https://github.com/amreshkumar/bodhi/pulls";

export type ContributionTone = "blue" | "green" | "yellow" | "purple" | "red";
export type ContributionIcon = typeof Lightbulb;
export type ContributionAnalyticsAction =
	| "pull_requests"
	| "contributing_guide"
	| "issues"
	| "copy_diagnostics";

export interface ContributionLink {
	analyticsAction: ContributionAnalyticsAction;
	ctaLabelKey: TranslationKey;
	labelKey: TranslationKey;
	url: string;
}

export interface ContributionPath extends ContributionLink {
	titleKey: TranslationKey;
	descriptionKey: TranslationKey;
	icon: ContributionIcon;
	tone: ContributionTone;
	secondaryLink?: ContributionLink;
}

export const CONTRIBUTION_ANALYTICS_EVENT = "contribution_action_clicked";
export const CONTRIBUTION_ANALYTICS_SURFACE = "contribute_dialog";

export const CONTRIBUTION_PATHS = [
	{
		analyticsAction: "pull_requests",
		titleKey: "feedback.contributeCode.title",
		descriptionKey: "feedback.contributeCode.description",
		ctaLabelKey: "feedback.contributeCode.cta",
		labelKey: "feedback.contributeCode.linkLabel",
		url: TOLARIA_GITHUB_PULL_REQUESTS_URL,
		icon: GitPullRequest,
		tone: "yellow",
		secondaryLink: {
			analyticsAction: "contributing_guide",
			ctaLabelKey: "feedback.contributingGuide.cta",
			labelKey: "feedback.contributingGuide.linkLabel",
			url: TOLARIA_GITHUB_CONTRIBUTING_URL,
		},
	},
] satisfies ContributionPath[];

export const BUG_REPORT_PATH = {
	analyticsAction: "issues",
	titleKey: "feedback.reportBug.title",
	descriptionKey: "feedback.reportBug.description",
	ctaLabelKey: "feedback.reportBug.cta",
	labelKey: "feedback.reportBug.linkLabel",
	url: TOLARIA_GITHUB_ISSUES_URL,
	icon: Bug,
	tone: "red",
} satisfies ContributionPath;
