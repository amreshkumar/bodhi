import { optionalNativeWorkspaceAccessModule } from "./nativeWorkspaceAccess";

export type LinkedFolderSyncResult = {
	linked: boolean;
	changed: boolean;
	conflict: boolean;
};

/**
 * The linked-folder half of native workspace access (ADR 0217): iOS keeps it in
 * TolariaWorkspaceAccess, Android in TolariaLinkedFolders (ADR 0341). Linking a
 * new folder is a separate step on Android, after the system picker returned it.
 */
export type LinkedFolderModule = {
	isWorkspaceLinked?: (root: string) => boolean;
	syncLinkedWorkspace?: (root: string) => Promise<LinkedFolderSyncResult>;
	reviewLinkedConflicts?: (root: string) => Promise<string>;
	resolveLinkedConflicts?: (
		root: string,
		review: string,
		choices: Record<string, string>,
	) => Promise<boolean>;
	/** Copies the picked folder into `root` (which must not exist yet) and links them. */
	connectLinkedFolder?: (folder: string, root: string) => Promise<void>;
	/** Documents-relative path of the working copy already linked to `folder`. */
	linkedWorkingCopy?: (folder: string) => Promise<string | null>;
};

export function optionalLinkedFolderModule(): LinkedFolderModule | null {
	return optionalNativeWorkspaceAccessModule();
}
