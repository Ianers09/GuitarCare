import { useRef, useState } from "react";
import { CheckCircle2, CloudUpload, ImagePlus, RefreshCw, Trash2 } from "lucide-react";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { useToast } from "./Feedback";

const ALLOWED = ["image/jpeg", "image/png", "image/webp"];
const MAX_BYTES = 5 * 1024 * 1024;

/**
 * Drag-and-drop photo picker. Validates type/size in the browser, shows an instant local preview,
 * uploads through the backend (Cloudinary or local fallback) with a live progress bar.
 */
export default function ImageUpload({ value, onChange, onBusyChange, label = "Photo" }) {
  const input = useRef(null);
  const toast = useToast();
  const [dragging, setDragging] = useState(false);
  const [progress, setProgress] = useState(null);
  const [preview, setPreview] = useState(null);
  const [error, setError] = useState("");

  const busy = progress !== null;
  const shown = preview || value;

  async function handleFile(file) {
    if (!file || busy) return;
    setError("");
    if (!ALLOWED.includes(file.type)) { setError("Use a JPG, PNG, or WEBP image."); return; }
    if (file.size > MAX_BYTES) { setError(`That image is ${(file.size / 1048576).toFixed(1)} MB. The limit is 5 MB.`); return; }

    const localUrl = URL.createObjectURL(file);
    setPreview(localUrl);
    setProgress(0);
    onBusyChange?.(true);
    try {
      const result = await guitarService.uploadImage(file, setProgress);
      onChange(result.secureUrl);
      if (result.storage === "local") toast.info("Photo saved", result.message);
      else toast.success("Photo uploaded", result.message);
    } catch (err) {
      setError(getApiError(err));
      setPreview(null);
    } finally {
      URL.revokeObjectURL(localUrl);
      setPreview(null);
      setProgress(null);
      onBusyChange?.(false);
    }
  }

  function onDrop(e) {
    e.preventDefault();
    setDragging(false);
    handleFile(e.dataTransfer.files?.[0]);
  }

  return (
    <div className="field">
      <label>{label}<span className="field-optional">Optional</span></label>
      <div
        className={`dropzone${dragging ? " is-dragging" : ""}${shown ? " has-image" : ""}${error ? " has-error" : ""}`}
        onDragOver={(e) => { e.preventDefault(); setDragging(true); }}
        onDragLeave={() => setDragging(false)}
        onDrop={onDrop}
        onClick={() => !shown && !busy && input.current?.click()}
        onKeyDown={(e) => (e.key === "Enter" || e.key === " ") && !shown && input.current?.click()}
        role={shown ? undefined : "button"}
        tabIndex={shown ? -1 : 0}
        aria-label={shown ? undefined : "Upload a photo"}
      >
        {shown ? (
          <div className="dropzone-preview">
            <img src={shown} alt="Selected" />
            {busy && (
              <div className="upload-overlay">
                <div className="upload-progress"><span style={{ width: `${progress}%` }} /></div>
                <strong>{progress < 100 ? `Uploading… ${progress}%` : "Processing…"}</strong>
              </div>
            )}
            {!busy && (
              <div className="dropzone-actions">
                <span className="upload-done"><CheckCircle2 size={14} /> Ready</span>
                <button type="button" className="chip-btn" onClick={(e) => { e.stopPropagation(); input.current?.click(); }}><RefreshCw size={14} /> Replace</button>
                <button type="button" className="chip-btn chip-danger" onClick={(e) => { e.stopPropagation(); onChange(""); }}><Trash2 size={14} /> Remove</button>
              </div>
            )}
          </div>
        ) : (
          <div className="dropzone-empty">
            <span className="dropzone-icon">{dragging ? <CloudUpload size={22} /> : <ImagePlus size={22} />}</span>
            <strong>{dragging ? "Drop to upload" : "Drag a photo here, or click to browse"}</strong>
            <span>JPG, PNG or WEBP · up to 5 MB</span>
          </div>
        )}
        <input ref={input} type="file" accept={ALLOWED.join(",")} hidden onChange={(e) => { handleFile(e.target.files?.[0]); e.target.value = ""; }} />
      </div>
      {error && <p className="field-error" role="alert">{error}</p>}
    </div>
  );
}
