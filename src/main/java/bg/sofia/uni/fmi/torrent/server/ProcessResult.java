package bg.sofia.uni.fmi.torrent.server;

import java.util.List;

record ProcessResult(List<String> responseLines, String recognizedUsername) {
    // recognizedUsername is null for non-register commands
}
