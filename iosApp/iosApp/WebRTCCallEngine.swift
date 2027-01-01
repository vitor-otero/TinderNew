import AVFoundation
import Shared
import UIKit
import WebRTC

/// O lado iOS das chamadas. A lógica (tocar, atender, desligar) fica em Calls.kt.
final class WebRTCCallEngine: NSObject, IosCallEngine {
    private static let factory: RTCPeerConnectionFactory = {
        RTCInitializeSSL()
        return RTCPeerConnectionFactory(
            encoderFactory: RTCDefaultVideoEncoderFactory(),
            decoderFactory: RTCDefaultVideoDecoderFactory()
        )
    }()

    private let noConstraints = RTCMediaConstraints(mandatoryConstraints: nil, optionalConstraints: nil)
    private var listener: CallListener?
    private var connection: RTCPeerConnection?
    private var audioTrack: RTCAudioTrack?
    private var localVideo: RTCVideoTrack?
    private var remoteVideo: RTCVideoTrack?
    private var remoteView: RTCMTLVideoView?
    private var capturer: RTCCameraVideoCapturer?
    private var position = AVCaptureDevice.Position.front

    func start(video: Bool, urls: [String], username: String, credential: String, listener: CallListener) {
        self.listener = listener

        let config = RTCConfiguration()
        config.iceServers = [RTCIceServer(urlStrings: urls, username: username, credential: credential)]
        config.iceTransportPolicy = .relay
        config.sdpSemantics = .unifiedPlan
        guard let connection = Self.factory.peerConnection(with: config, constraints: noConstraints, delegate: self) else {
            listener.onFailed()
            return
        }
        self.connection = connection

        let audio = Self.factory.audioTrack(with: Self.factory.audioSource(with: noConstraints), trackId: "audio")
        connection.add(audio, streamIds: ["call"])
        audioTrack = audio

        if video {
            let source = Self.factory.videoSource()
            let track = Self.factory.videoTrack(with: source, trackId: "video")
            connection.add(track, streamIds: ["call"])
            localVideo = track
            capturer = RTCCameraVideoCapturer(delegate: source)
            startCamera()
        }
    }

    func createOffer() {
        connection?.offer(for: noConstraints) { [weak self] description, _ in self?.use(description) }
    }

    func receiveOffer(sdp: String) {
        connection?.setRemoteDescription(RTCSessionDescription(type: .offer, sdp: sdp)) { [weak self] error in
            guard let self else { return }
            if error != nil { return self.fail() }
            self.connection?.answer(for: self.noConstraints) { [weak self] description, _ in self?.use(description) }
        }
    }

    func receiveAnswer(sdp: String) {
        connection?.setRemoteDescription(RTCSessionDescription(type: .answer, sdp: sdp)) { [weak self] error in
            if error != nil { self?.fail() }
        }
    }

    func addCandidate(sdp: String, sdpMid: String?, sdpMLineIndex: Int32) {
        connection?.add(RTCIceCandidate(sdp: sdp, sdpMLineIndex: sdpMLineIndex, sdpMid: sdpMid)) { _ in }
    }

    func setMicrophone(on: Bool) { audioTrack?.isEnabled = on }

    func setCamera(on: Bool) {
        localVideo?.isEnabled = on
        if on { startCamera() } else { capturer?.stopCapture() }
    }

    func flipCamera() {
        position = position == .front ? .back : .front
        startCamera()
    }

    func setSpeaker(on: Bool) {
        let session = RTCAudioSession.sharedInstance()
        session.lockForConfiguration()
        try? session.overrideOutputAudioPort(on ? .speaker : .none)
        session.unlockForConfiguration()
        wantsSpeaker = on
    }
    private var wantsSpeaker = false

    func makeVideoView(local: Bool) -> UIView {
        let view = RTCMTLVideoView(frame: .zero)
        view.videoContentMode = .scaleAspectFill
        if local {
            view.transform = CGAffineTransform(scaleX: -1, y: 1)
            localVideo?.add(view)
        } else {
            remoteView = view
            remoteVideo?.add(view)
        }
        return view
    }

    func close() {
        listener = nil
        capturer?.stopCapture()
        connection?.close()
        connection = nil
        localVideo = nil
        remoteVideo = nil
        remoteView = nil
    }

    private func use(_ description: RTCSessionDescription?) {
        guard let description else { return fail() }
        connection?.setLocalDescription(description) { [weak self] error in
            if error != nil { self?.fail() } else { self?.listener?.onLocalDescription(sdp: description.sdp) }
        }
    }

    private func fail() { listener?.onFailed() }

    private func startCamera() {
        let cameras = RTCCameraVideoCapturer.captureDevices()
        guard let capturer, let camera = cameras.first(where: { $0.position == position }) ?? cameras.first else { return }
        // O formato mais próximo de 1280x720.
        let format = RTCCameraVideoCapturer.supportedFormats(for: camera).min { a, b in
            func distance(_ f: AVCaptureDevice.Format) -> Int32 {
                let size = CMVideoFormatDescriptionGetDimensions(f.formatDescription)
                return abs(size.width - 1280) + abs(size.height - 720)
            }
            return distance(a) < distance(b)
        }
        guard let format else { return }
        let fastest = format.videoSupportedFrameRateRanges.map(\.maxFrameRate).max() ?? 30
        capturer.startCapture(with: camera, format: format, fps: Int(min(fastest, 30)))
    }
}

extension WebRTCCallEngine: RTCPeerConnectionDelegate {
    func peerConnection(_ peerConnection: RTCPeerConnection, didGenerate candidate: RTCIceCandidate) {
        listener?.onCandidate(sdp: candidate.sdp, sdpMid: candidate.sdpMid, sdpMLineIndex: candidate.sdpMLineIndex)
    }

    func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCPeerConnectionState) {
        switch newState {
        case .connected:
            DispatchQueue.main.async { [weak self] in
                guard let self else { return }
                // O WebRTC configura o áudio ao conectar, então o alto-falante precisa ser aplicado de novo.
                self.setSpeaker(on: self.wantsSpeaker)
                self.listener?.onConnected()
            }
        case .failed: fail()
        default: break
        }
    }

    func peerConnection(_ peerConnection: RTCPeerConnection, didAdd rtpReceiver: RTCRtpReceiver, streams mediaStreams: [RTCMediaStream]) {
        guard let track = rtpReceiver.track as? RTCVideoTrack else { return }
        DispatchQueue.main.async { [weak self] in
            guard let self else { return }
            self.remoteVideo = track
            if let view = self.remoteView { track.add(view) }
        }
    }

    func peerConnection(_ peerConnection: RTCPeerConnection, didChange stateChanged: RTCSignalingState) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didAdd stream: RTCMediaStream) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didRemove stream: RTCMediaStream) {}
    func peerConnectionShouldNegotiate(_ peerConnection: RTCPeerConnection) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceConnectionState) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didChange newState: RTCIceGatheringState) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didRemove candidates: [RTCIceCandidate]) {}
    func peerConnection(_ peerConnection: RTCPeerConnection, didOpen dataChannel: RTCDataChannel) {}
}
