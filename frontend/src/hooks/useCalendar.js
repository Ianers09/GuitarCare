import { useCallback, useEffect, useState } from "react";
import guitarService from "../services/guitarService";
import { getApiError, getFallbackUrl } from "../services/api";
import { useToast } from "../components/Feedback";

/**
 * Adds a schedule to Google Calendar. With OAuth connected it calls the backend (Calendar API);
 * otherwise, or when Google fails, it falls back to a pre-filled Google Calendar link.
 */
export default function useCalendar() {
  const toast = useToast();
  const [status, setStatus] = useState({ configured: false, connected: false, loaded: false });
  const [pending, setPending] = useState(null);

  const refresh = useCallback(() => guitarService.calendarStatus()
    .then((s) => setStatus({ ...s, loaded: true }))
    .catch(() => setStatus({ configured: false, connected: false, loaded: true })), []);

  useEffect(() => { refresh(); }, [refresh]);

  const addToCalendar = useCallback(async (schedule, onSynced) => {
    if (pending) return;
    setPending(schedule.id);
    try {
      if (status.connected) {
        const result = await guitarService.syncToCalendar(schedule.id);
        toast.success("Added to Google Calendar", result.message, result.eventUrl ? { action: { label: "Open event", href: result.eventUrl } } : undefined);
        onSynced?.();
      } else {
        const popup = window.open("about:blank", "_blank");
        const link = await guitarService.calendarLink(schedule.id);
        if (popup) popup.location.href = link.eventUrl;
        else toast.info("Open Google Calendar", "Your browser blocked the pop-up.", { action: { label: "Open pre-filled event", href: link.eventUrl } });
      }
    } catch (err) {
      const fallback = getFallbackUrl(err);
      if (fallback) {
        toast.warning("Google Calendar unavailable", getApiError(err), { action: { label: "Use pre-filled event instead", href: fallback } });
        refresh();
      } else {
        toast.error("Couldn't add to calendar", getApiError(err));
      }
    } finally {
      setPending(null);
    }
  }, [pending, status.connected, toast, refresh]);

  const connect = useCallback(async () => {
    try {
      const { authorizationUrl } = await guitarService.connectCalendar();
      window.location.href = authorizationUrl;
    } catch (err) {
      toast.error("Couldn't connect Google Calendar", getApiError(err));
    }
  }, [toast]);

  const disconnect = useCallback(async () => {
    try {
      await guitarService.disconnectCalendar();
      toast.success("Google Calendar disconnected");
      refresh();
    } catch (err) {
      toast.error("Couldn't disconnect", getApiError(err));
    }
  }, [toast, refresh]);

  return { status, pending, addToCalendar, connect, disconnect, refresh };
}
