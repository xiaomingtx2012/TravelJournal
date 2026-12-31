'use strict'

const { contextBridge, ipcRenderer } = require('electron')

/** 渲染进程只能通过这一层碰到主进程，能力是白名单 */
contextBridge.exposeInMainWorld('travel', {
  init: () => ipcRenderer.invoke('app:init'),
  saveTrips: (trips) => ipcRenderer.invoke('trips:save', trips),
  saveSettings: (patch) => ipcRenderer.invoke('settings:save', patch),

  testDav: () => ipcRenderer.invoke('webdav:test'),
  listDav: () => ipcRenderer.invoke('webdav:list'),
  backupDav: () => ipcRenderer.invoke('webdav:backup'),
  restoreDav: (name) => ipcRenderer.invoke('webdav:restore', name),
  syncNow: () => ipcRenderer.invoke('sync:now'),

  exportBackup: () => ipcRenderer.invoke('backup:export'),
  importBackup: () => ipcRenderer.invoke('backup:import'),

  savePoster: (dataUrl) => ipcRenderer.invoke('poster:save', dataUrl),
  importPhotos: () => ipcRenderer.invoke('photos:import'),
  photosAll: () => ipcRenderer.invoke('photos:all'),
  photosSet: (tripId, list) => ipcRenderer.invoke('photos:set', tripId, list),
  openExternal: (url) => ipcRenderer.invoke('shell:open', url),
  revealData: () => ipcRenderer.invoke('app:reveal')
})
