package com.asmln.susek.model;

public sealed interface FileDownload permits FileStreamDownload, FileNotChangedDownload {
}
