import { beforeEach, expect, it, vi } from 'vitest'
import type { ManagedGitVaultCatalog } from './managedGitVaults'
import { activateManagedGitVault, forgetManagedVault } from './managedGitStorage.native'
import { activateManagedLocalVault, initializeLocalVaultCatalog, managedLocalSelection, rememberLocalVault } from './managedLocalStorage.native'

const disk = vi.hoisted(() => ({
  catalog: { vaults: [], activeId: null } as ManagedGitVaultCatalog,
  directories: new Set<string>(), copies: [] as string[], counter: 0, legacy: true,
}))
const linkedFolders = vi.hoisted(() => ({
  module: null as null | {
    connectLinkedFolder: (folder: string, root: string) => Promise<void>
    linkedWorkingCopy: (folder: string) => Promise<string | null>
    syncLinkedWorkspace: () => Promise<{ linked: boolean; changed: boolean; conflict: boolean }>
  },
  links: new Map<string, string>(),
}))
vi.mock('../linkedFolderModule', () => ({ optionalLinkedFolderModule: () => linkedFolders.module }))
vi.mock('expo-crypto', () => ({ randomUUID: () => `test-${++disk.counter}` }))
vi.mock('./expoGitFileSystem', () => ({ createExpoGitFileSystem: () => ({}) }))
vi.mock('./managedCatalogFile.native', () => ({
  readManagedCatalogFile: async () => structuredClone(disk.catalog),
  writeManagedCatalogFile: async (catalog: ManagedGitVaultCatalog) => { disk.catalog = structuredClone(catalog) },
}))
vi.mock('../nativeWorkspacePicker', () => ({
  restoreNativeWorkspaceDirectory: async () => disk.legacy ? { vaultLabel: 'Legacy', vaultRootUri: 'file:///documents/Tolaria%20Vault/' } : null,
}))
vi.mock('expo-file-system', () => ({
  Paths: { document: { uri: 'file:///documents/' } },
  Directory: class {
    uri: string
    constructor(...parts: (string | { uri: string })[]) {
      this.uri = parts.map(part => typeof part === 'string' ? part : part.uri).map(part => part.replace(/\/$/u, '')).join('/')
    }
    get exists() { return disk.directories.has(this.uri) }
    get parentDirectory() { return { create: () => {} } }
    copy(destination: { uri: string }) { disk.copies.push(destination.uri); disk.directories.add(destination.uri) }
  },
}))

beforeEach(() => {
  disk.catalog = { vaults: [], activeId: null }
  disk.directories = new Set(['file:///documents/Tolaria Vault'])
  disk.copies = []; disk.counter = 0; disk.legacy = true
  linkedFolders.module = null
  linkedFolders.links = new Map()
})

function androidLinkedFolders() {
  const connect = vi.fn(async (folder: string, root: string) => {
    const directory = decodeURIComponent(root.slice('file:///documents/'.length))
    linkedFolders.links.set(folder, directory)
    disk.directories.add(root)
  })
  linkedFolders.module = {
    connectLinkedFolder: connect,
    linkedWorkingCopy: async folder => linkedFolders.links.get(folder) ?? null,
    syncLinkedWorkspace: async () => ({ linked: true, changed: false, conflict: false }),
  }
  return connect
}

it('links a picked Android folder instead of copying it once', async () => {
  const connect = androidLinkedFolders()
  await initializeLocalVaultCatalog()
  const folder = 'content://com.android.externalstorage.documents/tree/primary%3ANotes'
  const linked = await rememberLocalVault({ vaultAlias: null, vaultLabel: 'Notes', vaultRootUri: folder })
  expect(linked.directory).toBe('Local Vaults/local-test-1')
  expect(connect).toHaveBeenCalledWith(folder, 'file:///documents/Local Vaults/local-test-1')
  expect(disk.copies).toEqual([])
})

it('reopens the linked copy when the same Android folder is chosen again', async () => {
  const connect = androidLinkedFolders()
  await initializeLocalVaultCatalog()
  const folder = 'content://com.android.externalstorage.documents/tree/primary%3ANotes'
  const first = await rememberLocalVault({ vaultAlias: null, vaultLabel: 'Notes', vaultRootUri: folder })
  const again = await rememberLocalVault({ vaultAlias: null, vaultLabel: 'Notes', vaultRootUri: folder })
  expect(again).toEqual(first)
  expect(connect).toHaveBeenCalledTimes(1)
  expect(disk.catalog.localVaults?.filter(vault => vault.directory === first.directory)).toHaveLength(1)
  expect(disk.catalog.activeLocalId).toBe(first.id)
})

it('registers the legacy import in place once and does not resurrect a forgotten vault', async () => {
  const migrated = await initializeLocalVaultCatalog()
  expect(migrated.activeLocalId).toBe('local-legacy')
  expect(disk.copies).toEqual([])
  await forgetManagedVault('local-legacy')
  expect((await initializeLocalVaultCatalog()).localVaults).toEqual([])
  expect(disk.directories.has('file:///documents/Tolaria Vault')).toBe(true)
})

it('remembers independent local copies and switches without overwriting or deleting files', async () => {
  await initializeLocalVaultCatalog()
  const imported = await rememberLocalVault({ vaultAlias: null, vaultLabel: 'Second', vaultRootUri: 'content://provider/second' })
  expect(imported.directory).toBe('Local Vaults/local-test-1')
  const directories = [...disk.directories]
  expect((await managedLocalSelection(imported)).vaultLabel).toBe('Second')
  const legacy = disk.catalog.localVaults?.[0]
  if (!legacy) throw new Error('Legacy import missing')
  await activateManagedLocalVault(legacy)
  expect(disk.catalog.activeLocalId).toBe(legacy.id)
  await activateManagedLocalVault(imported)
  expect(disk.catalog.activeLocalId).toBe(imported.id)
  await forgetManagedVault(imported.id)
  expect(disk.catalog.activeLocalId).toBeNull()
  expect([...disk.directories]).toEqual(directories)
})

it('keeps Git active during migration and clears the other active pointer when switching', async () => {
  disk.catalog = { vaults: [{ id: 'git-one', label: 'Git', repositoryUrl: 'https://github.com/team/notes.git' }], activeId: 'git-one' }
  const migrated = await initializeLocalVaultCatalog()
  expect(migrated.activeId).toBe('git-one')
  expect(migrated.activeLocalId).toBeNull()
  const local = migrated.localVaults?.[0]
  if (!local) throw new Error('Local missing')
  await activateManagedLocalVault(local)
  expect(disk.catalog.activeId).toBeNull()
  await activateManagedGitVault('git-one')
  expect(disk.catalog.activeLocalId).toBeNull()
  await forgetManagedVault('git-one')
  expect(disk.catalog.activeId).toBeNull()
  expect(disk.catalog.localVaults).toHaveLength(1)
})

it('refuses a missing local directory without replacing the active selection', async () => {
  await initializeLocalVaultCatalog()
  const before = structuredClone(disk.catalog)
  await expect(activateManagedLocalVault({ id: 'missing', label: 'Missing', directory: 'Local Vaults/missing' })).rejects.toThrow('vaultNotFound')
  expect(disk.catalog).toEqual(before)
})
