import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import {
  faArrowLeft, faArrowRight, faArrowUpRightFromSquare, faCamera, faCheck, faChevronLeft, faChevronRight,
  faCircleInfo, faClockRotateLeft, faCloudArrowUp, faEnvelopeCircleCheck, faGear, faGuitar, faHouse,
  faKey, faLink, faLinkSlash, faMagnifyingGlass, faPen, faPlus, faRightFromBracket, faRotateRight,
  faTableCellsLarge, faTriangleExclamation, faUserShield, faUsers, faWrench, faXmark,
} from "@fortawesome/free-solid-svg-icons";
import {
  faCalendarCheck, faCalendarDays, faCalendarPlus, faCircleCheck, faCircleXmark, faClock,
  faEnvelope, faEye, faEyeSlash, faImage, faTrashCan, faUser,
} from "@fortawesome/free-regular-svg-icons";

// Font Awesome icons behind the same names the components already use.
function make(icon) {
  function Icon({ size = 16, className, style, title, ...rest }) {
    delete rest.strokeWidth;
    return (
      <FontAwesomeIcon icon={icon} className={className} title={title}
        style={{ width: size, height: size, fontSize: size, ...style }} aria-hidden={title ? undefined : true} {...rest} />
    );
  }
  return Icon;
}

export const AlertTriangle = make(faTriangleExclamation);
export const ArrowLeft = make(faArrowLeft);
export const ArrowRight = make(faArrowRight);
export const ArrowUpRight = make(faArrowUpRightFromSquare);
export const ExternalLink = make(faArrowUpRightFromSquare);
export const CalendarCheck2 = make(faCalendarCheck);
export const CalendarClock = make(faCalendarDays);
export const CalendarPlus = make(faCalendarPlus);
export const Check = make(faCheck);
export const CheckCircle2 = make(faCircleCheck);
export const ChevronLeft = make(faChevronLeft);
export const ChevronRight = make(faChevronRight);
export const Clock = make(faClock);
export const CloudUpload = make(faCloudArrowUp);
export const Eye = make(faEye);
export const EyeOff = make(faEyeSlash);
export const Guitar = make(faGuitar);
export const History = make(faClockRotateLeft);
export const Home = make(faHouse);
export const ImageIcon = make(faImage);
export const ImagePlus = make(faImage);
export const Info = make(faCircleInfo);
export const KeyRound = make(faKey);
export const LayoutDashboard = make(faTableCellsLarge);
export const Link2 = make(faLink);
export const Link2Off = make(faLinkSlash);
export const LogOut = make(faRightFromBracket);
export const Mail = make(faEnvelope);
export const MailCheck = make(faEnvelopeCircleCheck);
export const Pencil = make(faPen);
export const Plus = make(faPlus);
export const RefreshCw = make(faRotateRight);
export const Search = make(faMagnifyingGlass);
export const Settings = make(faGear);
export const Trash2 = make(faTrashCan);
export const UserRound = make(faUser);
export const Wrench = make(faWrench);
export const X = make(faXmark);
export const XCircle = make(faCircleXmark);
export const Camera = make(faCamera);
export const Users = make(faUsers);
export const UserShield = make(faUserShield);
