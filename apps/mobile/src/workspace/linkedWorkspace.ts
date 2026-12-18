import { withLinkedWorkspaceSync } from "./git/workspaceOperationQueue";
import { withSavedWorkspace } from "./git/workspaceWriteQueue";
import {
	type LinkedFolderModule,
	optionalLinkedFolderModule,
} from "./linkedFolderModule";

export function isWorkspaceLinked(
	root: string | undefined,
	native = optionalLinkedFolderModule(),
) {
	if (!root) return false;
	return native?.isWorkspaceLinked?.(root) ?? false;
}

export async function syncLinkedWorkspace(
	root: string,
	native: LinkedFolderModule | null = optionalLinkedFolderModule(),
) {
	const sync = native?.syncLinkedWorkspace;
	if (!sync) throw new Error("linkedFolderUnavailable");
	try {
		return await withSavedWorkspace(root, () =>
			withLinkedWorkspaceSync(root, () => sync(root)),
		);
	} catch {
		throw new Error("linkedFolderUnavailable");
	}
}
