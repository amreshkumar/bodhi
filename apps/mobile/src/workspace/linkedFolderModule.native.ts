import { requireOptionalNativeModule } from "expo";
import type { LinkedFolderModule } from "./linkedFolderModule";
import { optionalNativeWorkspaceAccessModule } from "./nativeWorkspaceAccess";

let cachedModule: LinkedFolderModule | null | undefined;

export function optionalLinkedFolderModule(): LinkedFolderModule | null {
	if (cachedModule !== undefined) return cachedModule;
	const workspaceAccess = optionalNativeWorkspaceAccessModule();
	cachedModule = workspaceAccess?.syncLinkedWorkspace
		? workspaceAccess
		: requireOptionalNativeModule<LinkedFolderModule>("TolariaLinkedFolders");
	return cachedModule;
}

export type {
	LinkedFolderModule,
	LinkedFolderSyncResult,
} from "./linkedFolderModule";
